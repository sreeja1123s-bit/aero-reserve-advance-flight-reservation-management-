package com.aeroreserve.web;

import com.aeroreserve.AppContext;
import com.aeroreserve.model.AddOn;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingAddOn;
import com.aeroreserve.model.BookingDraft;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.Cancellation;
import com.aeroreserve.model.CancellationRecord;
import com.aeroreserve.model.DashboardStats;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightForm;
import com.aeroreserve.model.FlightSearchCriteria;
import com.aeroreserve.model.FlightStatus;
import com.aeroreserve.model.Gender;
import com.aeroreserve.model.Location;
import com.aeroreserve.model.Passenger;
import com.aeroreserve.model.PassengerRecord;
import com.aeroreserve.model.Payment;
import com.aeroreserve.model.PaymentMethod;
import com.aeroreserve.model.PaymentRequest;
import com.aeroreserve.model.PaymentResult;
import com.aeroreserve.model.RevenuePoint;
import com.aeroreserve.model.RouteRevenue;
import com.aeroreserve.model.Seat;
import com.aeroreserve.model.User;
import com.aeroreserve.utils.AppException;
import com.aeroreserve.utils.AuthException;
import com.aeroreserve.utils.ValidationException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * JSON API for the embedded browser console. It is a thin transport layer over the same services
 * and controllers used by the Swing application, so both interfaces share all business rules.
 */
final class ApiHandler implements HttpHandler {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter HUMAN_DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final AppContext context;
    private final WebSessions sessions;
    private final Gson gson = new GsonBuilder().serializeNulls().create();

    ApiHandler(AppContext context, WebSessions sessions) {
        this.context = context;
        this.sessions = sessions;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String method = exchange.getRequestMethod().toUpperCase(Locale.ROOT);
            String path = exchange.getRequestURI().getPath();
            String route = path.length() <= 4 ? "/" : path.substring(4);
            if (route.isEmpty()) {
                route = "/";
            }

            if ("POST".equals(method) && "/login".equals(route)) {
                login(exchange);
                return;
            }
            if ("POST".equals(method) && "/register".equals(route)) {
                register(exchange);
                return;
            }
            if ("POST".equals(method) && "/logout".equals(route)) {
                logout(exchange);
                return;
            }

            if (route.startsWith("/admin/")) {
                admin(exchange, method, route);
                return;
            }

            if ("GET".equals(method) && "/me".equals(route)) {
                User user = requireUser(exchange);
                send(exchange, 200, Map.of("user", userJson(user)));
                return;
            }
            if ("GET".equals(method) && "/locations".equals(route)) {
                send(exchange, 200, context.getFlightSearchController().locations().stream()
                        .map(this::locationJson).toList());
                return;
            }
            if ("GET".equals(method) && "/addons".equals(route)) {
                send(exchange, 200, context.getFlightSearchController().addOns().stream()
                        .map(this::addOnJson).toList());
                return;
            }
            if ("GET".equals(method) && "/search".equals(route)) {
                search(exchange);
                return;
            }
            if ("GET".equals(method) && "/upcoming".equals(route)) {
                int limit = intQuery(exchange, "limit", 8);
                send(exchange, 200, context.getFlightService()
                        .upcomingFlights(Math.max(1, Math.min(limit, 60))).stream()
                        .map(this::flightJson).toList());
                return;
            }

            if (route.matches("/flights/\\d+")) {
                long id = Long.parseLong(route.substring("/flights/".length()));
                send(exchange, 200, flightJson(context.getFlightService().getFlight(id)));
                return;
            }
            if (route.matches("/flights/\\d+/seats")) {
                String[] parts = route.split("/");
                long id = Long.parseLong(parts[2]);
                send(exchange, 200, context.getFlightService().seatMap(id).stream()
                        .map(this::seatJson).toList());
                return;
            }

            if (route.equals("/bookings") || route.startsWith("/bookings/")) {
                bookings(exchange, method, route);
                return;
            }

            throw new ApiError(404, "Endpoint not found.");
        } catch (ApiError error) {
            sendError(exchange, error.status, error.getMessage(), error.extra);
        } catch (AppException error) {
            sendError(exchange, 400, error.getMessage(), null);
        } catch (Exception error) {
            error.printStackTrace();
            sendError(exchange, 500, "Unexpected server error: " + safeMessage(error), null);
        } finally {
            exchange.close();
        }
    }

    // ------------------------------------------------------------------ auth

    private void login(HttpExchange exchange) throws IOException {
        JsonObject body = body(exchange);
        String email = text(body, "email", "");
        String password = text(body, "password", "");
        User user = context.getAuthService().login(email, password.toCharArray());
        String token = sessions.create(user);
        exchange.getResponseHeaders().add("Set-Cookie", cookie(token, 12 * 60 * 60));
        send(exchange, 200, Map.of("user", userJson(user)));
    }

    private void register(HttpExchange exchange) throws IOException {
        JsonObject body = body(exchange);
        char[] password = text(body, "password", "").toCharArray();
        char[] confirmation = text(body, "confirmation", new String(password)).toCharArray();
        User user = context.getAuthService().register(
                text(body, "fullName", ""),
                text(body, "email", ""),
                text(body, "phone", ""),
                password, confirmation);
        String token = sessions.create(user);
        exchange.getResponseHeaders().add("Set-Cookie", cookie(token, 12 * 60 * 60));
        send(exchange, 200, Map.of("user", userJson(user)));
    }

    private void logout(HttpExchange exchange) throws IOException {
        sessions.destroy(token(exchange));
        exchange.getResponseHeaders().add("Set-Cookie", cookie("", 0));
        send(exchange, 200, Map.of("message", "Signed out."));
    }

    private User requireUser(HttpExchange exchange) {
        String token = token(exchange);
        return sessions.user(token)
                .orElseThrow(() -> new ApiError(401, "Please sign in to continue."));
    }

    private void requireAdmin(HttpExchange exchange) {
        User user = requireUser(exchange);
        if (!user.isAdmin()) {
            throw new ApiError(403, "Administrator access is required.");
        }
    }

    private String token(HttpExchange exchange) {
        return WebSessions.tokenFromCookie(exchange.getRequestHeaders().getFirst("Cookie"));
    }

    // ------------------------------------------------------------------ passenger

    private void search(HttpExchange exchange) throws IOException {
        Map<String, String> query = query(exchange);
        long originId = parseLong(query.get("originId"), "originId");
        long destinationId = parseLong(query.get("destinationId"), "destinationId");
        int passengers = Integer.parseInt(query.getOrDefault("passengers", "1"));
        LocalDate date = parseDate(query.get("date"),
                LocalDate.now().plusDays(1));
        List<Location> locations = context.getFlightSearchController().locations();
        Location origin = location(locations, originId);
        Location destination = location(locations, destinationId);
        List<Flight> flights = context.getFlightSearchController().search(
                new FlightSearchCriteria(origin, destination, date, passengers));
        send(exchange, 200, flights.stream().map(this::flightJson).toList());
    }

    private void bookings(HttpExchange exchange, String method, String route) throws IOException {
        User user = requireUser(exchange);
        if ("/bookings".equals(route) && "GET".equals(method)) {
            send(exchange, 200, context.getBookingController().listUserBookings(user).stream()
                    .map(this::bookingJson).toList());
            return;
        }
        if ("/bookings".equals(route) && "POST".equals(method)) {
            createBooking(exchange, user);
            return;
        }
        String[] parts = route.split("/");
        if (parts.length < 3) {
            throw new ApiError(404, "Endpoint not found.");
        }
        long id = parseLong(parts[2], "bookingId");
        if (parts.length == 3 && "GET".equals(method)) {
            send(exchange, 200, bookingJson(
                    context.getBookingController().getBookingForUser(id, user, false)));
            return;
        }
        if (parts.length == 4 && "pay".equals(parts[3]) && "POST".equals(method)) {
            retryPayment(exchange, user, id);
            return;
        }
        if (parts.length == 4 && "cancel".equals(parts[3]) && "POST".equals(method)) {
            cancelBooking(exchange, user, id, false);
            return;
        }
        if (parts.length == 4 && "ticket".equals(parts[3]) && "GET".equals(method)) {
            ticket(exchange, user, id, false);
            return;
        }
        throw new ApiError(404, "Endpoint not found.");
    }

    private void createBooking(HttpExchange exchange, User user) throws IOException {
        JsonObject body = body(exchange);
        long flightId = parseLong(text(body, "flightId", null), "flightId");
        JsonArray passengerRows = body.has("passengers") && body.get("passengers").isJsonArray()
                ? body.getAsJsonArray("passengers") : new JsonArray();
        if (passengerRows.isEmpty()) {
            throw new ApiError(400, "At least one passenger is required.");
        }

        Flight flight = context.getFlightService().getFlight(flightId);
        BookingDraft draft = new BookingDraft(flight, passengerRows.size());
        for (int i = 0; i < passengerRows.size(); i++) {
            JsonObject row = passengerRows.get(i).getAsJsonObject();
            Passenger passenger = draft.getPassenger(i);
            passenger.setFullName(text(row, "fullName", ""));
            passenger.setAge(intValue(row, "age", 0));
            passenger.setGender(gender(text(row, "gender", "OTHER")));
            passenger.setEmail(text(row, "email", ""));
            passenger.setPhone(text(row, "phone", ""));
            passenger.setPassportNumber(text(row, "passportNumber", null));
        }
        draft.setContactEmail(text(body, "contactEmail", user.getEmail()));
        draft.setContactPhone(text(body, "contactPhone", user.getPhone()));

        Map<Long, Seat> seats = context.getFlightService().seatMap(flightId).stream()
                .collect(Collectors.toMap(Seat::getId, seat -> seat));
        JsonArray seatRows = body.has("seatIds") && body.get("seatIds").isJsonArray()
                ? body.getAsJsonArray("seatIds") : new JsonArray();
        if (seatRows.size() != passengerRows.size()) {
            throw new ApiError(400, "Select exactly one seat per passenger.");
        }
        for (JsonElement element : seatRows) {
            long seatId = element.getAsLong();
            Seat seat = seats.get(seatId);
            if (seat == null) {
                throw new ApiError(400, "A selected seat does not belong to this flight.");
            }
            if (!seat.isAvailable()) {
                throw new ApiError(409, "Seat " + seat.getSeatNumber()
                        + " was just taken. Please choose another seat.");
            }
            if (!draft.addSeat(seat)) {
                throw new ApiError(400, "Too many seats selected.");
            }
        }

        Map<Long, AddOn> addOns = context.getFlightSearchController().addOns().stream()
                .collect(Collectors.toMap(AddOn::getId, addOn -> addOn));
        if (body.has("addOnIds") && body.get("addOnIds").isJsonArray()) {
            for (JsonElement element : body.getAsJsonArray("addOnIds")) {
                AddOn addOn = addOns.get(element.getAsLong());
                if (addOn != null) {
                    draft.setAddOn(addOn, true);
                }
            }
        }

        PaymentRequest request = paymentRequest(body.getAsJsonObject("payment"));
        Booking pending = null;
        try {
            pending = context.getBookingController().createPendingBooking(user, draft);
            PaymentResult result = context.getBookingController().pay(pending.getId(), request);
            if (!result.success()) {
                Map<String, Object> failure = new LinkedHashMap<>();
                failure.put("error", result.message());
                failure.put("bookingId", pending.getId());
                failure.put("retryable", true);
                send(exchange, 402, failure);
                return;
            }
            completeBooking(result.booking());
            send(exchange, 200, bookingJson(result.booking()));
        } catch (RuntimeException error) {
            if (pending != null) {
                Map<String, Object> failure = new LinkedHashMap<>();
                failure.put("error", safeMessage(error));
                failure.put("bookingId", pending.getId());
                failure.put("retryable", true);
                send(exchange, 402, failure);
                return;
            }
            throw error;
        }
    }

    private void retryPayment(HttpExchange exchange, User user, long id) throws IOException {
        JsonObject body = body(exchange);
        Booking booking = context.getBookingController().getBookingForUser(id, user, false);
        if (!booking.isPending()) {
            throw new ApiError(400, "This booking is no longer awaiting payment.");
        }
        PaymentResult result = context.getBookingController()
                .pay(booking.getId(), paymentRequest(body.getAsJsonObject("payment")));
        if (!result.success()) {
            Map<String, Object> failure = new LinkedHashMap<>();
            failure.put("error", result.message());
            failure.put("bookingId", booking.getId());
            failure.put("retryable", true);
            send(exchange, 402, failure);
            return;
        }
        completeBooking(result.booking());
        send(exchange, 200, bookingJson(result.booking()));
    }

    private void completeBooking(Booking booking) {
        try {
            context.getBookingController().generateTicket(booking);
        } catch (RuntimeException ignored) {
            // A ticket failure must not hide a successful payment.
        }
        try {
            context.getBookingController().sendConfirmation(booking);
        } catch (RuntimeException ignored) {
            // Notifications are simulated.
        }
    }

    private void cancelBooking(HttpExchange exchange, User actor, long id, boolean admin)
            throws IOException {
        JsonObject body = body(exchange);
        String reason = text(body, "reason", admin ? "Cancelled by administrator" : "Cancelled by passenger");
        Booking cancelled = context.getBookingController()
                .cancel(id, actor, reason, admin);
        try {
            context.getBookingController().sendCancellation(cancelled);
        } catch (RuntimeException ignored) {
            // Notification failures must not roll back a cancellation.
        }
        send(exchange, 200, bookingJson(cancelled));
    }

    private void ticket(HttpExchange exchange, User user, long id, boolean admin) throws IOException {
        Booking booking = context.getBookingController().getBookingForUser(id, user, admin);
        if (!booking.isConfirmed()) {
            throw new ApiError(400, "An e-ticket is available only after payment is confirmed.");
        }
        Path path = context.getBookingController().generateTicket(booking);
        sendFile(exchange, path, "application/pdf",
                "AeroReserve-" + booking.getPnr() + ".pdf");
    }

    // ------------------------------------------------------------------ admin

    private void admin(HttpExchange exchange, String method, String route) throws IOException {
        requireAdmin(exchange);
        switch (route) {
            case "/admin/stats" -> send(exchange, 200, statsJson(
                    context.getAdminController().stats()));
            case "/admin/revenue" -> {
                int days = intQuery(exchange, "days", 7);
                send(exchange, 200, context.getAdminController().revenue(days).stream()
                        .map(point -> Map.of(
                                "date", point.date().toString(),
                                "label", point.date().format(HUMAN_DATE),
                                "amount", point.amount()))
                        .toList());
            }
            case "/admin/routes" -> send(exchange, 200,
                    context.getAdminController().routeRevenue().stream()
                            .map(this::routeJson).toList());
            case "/admin/flights" -> {
                if ("GET".equals(method)) {
                    send(exchange, 200, context.getAdminController().flights().stream()
                            .map(this::flightJson).toList());
                } else if ("POST".equals(method)) {
                    saveFlight(exchange);
                } else {
                    throw new ApiError(405, "Method not allowed.");
                }
            }
            case "/admin/bookings" -> {
                Map<String, String> query = query(exchange);
                String text = query.getOrDefault("query", "");
                BookingStatus status = null;
                if (query.containsKey("status") && !query.get("status").isBlank()) {
                    try {
                        status = BookingStatus.valueOf(query.get("status"));
                    } catch (IllegalArgumentException ignored) {
                        // Unknown status means "all".
                    }
                }
                List<Booking> bookings = context.getAdminController().bookings(text, status);
                send(exchange, 200, bookings.stream().map(this::bookingJson).toList());
            }
            case "/admin/passengers" -> send(exchange, 200,
                    context.getAdminController().passengers().stream()
                            .map(this::passengerRecordJson).toList());
            case "/admin/cancellations" -> send(exchange, 200,
                    context.getAdminController().cancellations().stream()
                            .map(this::cancellationRecordJson).toList());
            case "/admin/users" -> send(exchange, 200,
                    context.getAdminController().users().stream().map(this::userJson).toList());
            case "/admin/export" -> {
                Path path = context.getAdminController().exportBookingsCsv(null);
                sendFile(exchange, path, "text/csv", path.getFileName().toString());
            }
            default -> {
                if (route.matches("/admin/flights/\\d+") && "DELETE".equals(method)) {
                    long id = parseLong(route.substring("/admin/flights/".length()), "flightId");
                    context.getAdminController().deleteFlight(id);
                    send(exchange, 200, Map.of("message", "Flight deleted."));
                    return;
                }
                if (route.matches("/admin/bookings/\\d+/cancel") && "POST".equals(method)) {
                    String[] parts = route.split("/");
                    long id = parseLong(parts[3], "bookingId");
                    User admin = requireUser(exchange);
                    cancelBooking(exchange, admin, id, true);
                    return;
                }
                throw new ApiError(404, "Endpoint not found.");
            }
        }
    }

    private void saveFlight(HttpExchange exchange) throws IOException {
        JsonObject body = body(exchange);
        Long id = body.has("id") && !body.get("id").isJsonNull() ? body.get("id").getAsLong() : null;
        String status = text(body, "status", "SCHEDULED");
        FlightForm form = new FlightForm(
                id,
                text(body, "flightNumber", ""),
                text(body, "airline", "AeroReserve"),
                parseLong(text(body, "originId", null), "originId"),
                parseLong(text(body, "destinationId", null), "destinationId"),
                parseDateTime(text(body, "departureTime", null)),
                intValue(body, "durationMinutes", 120),
                decimal(body, "basePrice"),
                intValue(body, "businessSeats", 0),
                intValue(body, "economySeats", 0),
                FlightStatus.valueOf(status.toUpperCase(Locale.ROOT)));
        Flight saved = id == null
                ? context.getAdminController().createFlight(form)
                : context.getAdminController().updateFlight(form);
        send(exchange, 200, flightJson(saved));
    }

    // ------------------------------------------------------------------ JSON mapping

    private Map<String, Object> userJson(User user) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", user.getId());
        json.put("fullName", user.getFullName());
        json.put("email", user.getEmail());
        json.put("phone", user.getPhone());
        json.put("role", user.getRole().name());
        json.put("roleLabel", user.getRole().getLabel());
        json.put("admin", user.isAdmin());
        json.put("initials", user.getInitials());
        return json;
    }

    private Map<String, Object> locationJson(Location location) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", location.getId());
        json.put("city", location.getCity());
        json.put("code", location.getAirportCode());
        json.put("country", location.getCountry());
        json.put("label", location.getDisplayName());
        return json;
    }

    private Map<String, Object> addOnJson(AddOn addOn) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", addOn.getId());
        json.put("code", addOn.getCode());
        json.put("name", addOn.getName());
        json.put("description", addOn.getDescription());
        json.put("price", addOn.getPrice());
        json.put("perPassenger", addOn.isPerPassenger());
        json.put("active", addOn.isActive());
        json.put("priceLabel", addOn.getPriceLabel());
        return json;
    }

    private Map<String, Object> flightJson(Flight flight) {
        if (flight == null) {
            return null;
        }
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", flight.getId());
        json.put("flightNumber", flight.getFlightNumber());
        json.put("airline", flight.getAirline());
        json.put("origin", flight.getOrigin() == null ? null : locationJson(flight.getOrigin()));
        json.put("destination", flight.getDestination() == null ? null : locationJson(flight.getDestination()));
        json.put("originCity", flight.getOriginCity());
        json.put("destinationCity", flight.getDestinationCity());
        json.put("originCode", flight.getOriginCode());
        json.put("destinationCode", flight.getDestinationCode());
        json.put("route", flight.getRoute());
        json.put("routeCodes", flight.getRouteCodes());
        json.put("departureTime", iso(flight.getDepartureTime()));
        json.put("arrivalTime", iso(flight.getArrivalTime()));
        json.put("departureDate", flight.getDepartureTime() == null ? null
                : flight.getDepartureTime().toLocalDate().toString());
        json.put("departureLabel", flight.getDepartureTime() == null ? "-"
                : flight.getDepartureTime().format(HUMAN_DATE));
        json.put("departureClock", flight.getDepartureTime() == null ? "-"
                : flight.getDepartureTime().format(CLOCK));
        json.put("arrivalClock", flight.getArrivalTime() == null ? "-"
                : flight.getArrivalTime().format(CLOCK));
        json.put("durationMinutes", flight.getDurationMinutes());
        json.put("durationLabel", duration(flight.getDurationMinutes()));
        json.put("basePrice", flight.getBasePrice());
        json.put("businessPrice", flight.getBasePrice()
                .multiply(com.aeroreserve.config.AppConfig.businessMultiplier())
                .setScale(2, java.math.RoundingMode.HALF_UP));
        json.put("businessSeats", flight.getBusinessSeats());
        json.put("economySeats", flight.getEconomySeats());
        json.put("availableSeats", flight.getAvailableSeats());
        json.put("totalSeats", flight.getTotalSeats());
        json.put("status", flight.getStatus().name());
        json.put("statusLabel", flight.getStatus().getLabel());
        json.put("arrivesNextDay", flight.arrivesNextDay());
        json.put("bookable", flight.isBookable());
        json.put("lowAvailability", flight.isLowAvailability());
        return json;
    }

    private Map<String, Object> seatJson(Seat seat) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", seat.getId());
        json.put("seatNumber", seat.getSeatNumber());
        json.put("row", seat.getRow());
        json.put("column", seat.getColumn());
        json.put("seatClass", seat.getSeatClass().name());
        json.put("classLabel", seat.getSeatClass().getLabel());
        json.put("price", seat.getPrice());
        json.put("available", seat.isAvailable());
        json.put("business", seat.isBusiness());
        return json;
    }

    private Map<String, Object> bookingJson(Booking booking) {
        if (booking == null) {
            return null;
        }
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", booking.getId());
        json.put("pnr", booking.getPnr());
        json.put("pnrDisplay", booking.getPnrDisplay());
        json.put("status", booking.getStatus().name());
        json.put("statusLabel", booking.getStatusLabel());
        json.put("route", booking.getRoute());
        json.put("flightNumber", booking.getFlightNumber());
        json.put("departureTime", iso(booking.getDepartureTime()));
        json.put("departureLabel", booking.getDepartureTime() == null ? "-"
                : booking.getDepartureTime().format(HUMAN_DATE));
        json.put("departureClock", booking.getDepartureTime() == null ? "-"
                : booking.getDepartureTime().format(CLOCK));
        json.put("seatNumbers", booking.getSeatNumbers());
        json.put("passengerNames", booking.getPassengerNames());
        json.put("passengerCount", booking.getPassengerCount());
        json.put("baseFare", booking.getBaseFare());
        json.put("taxes", booking.getTaxes());
        json.put("addOnTotal", booking.getAddOnTotal());
        json.put("totalAmount", booking.getTotalAmount());
        json.put("refundAmount", booking.getRefundAmount());
        json.put("contactEmail", booking.getContactEmail());
        json.put("contactPhone", booking.getContactPhone());
        json.put("customerName", booking.getCustomerName());
        json.put("customerEmail", booking.getCustomerEmail());
        json.put("createdAt", iso(booking.getCreatedAt()));
        json.put("createdLabel", booking.getCreatedAt() == null ? "-"
                : booking.getCreatedAt().format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")));
        json.put("canCancel", booking.getStatus() == BookingStatus.PENDING_PAYMENT
                || booking.getStatus() == BookingStatus.CONFIRMED);
        json.put("pending", booking.isPending());
        json.put("confirmed", booking.isConfirmed());
        json.put("flight", flightJson(booking.getFlight()));

        List<Map<String, Object>> passengers = new ArrayList<>();
        for (Passenger passenger : booking.getPassengers()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", passenger.getFullName());
            row.put("age", passenger.getAge());
            row.put("gender", passenger.getGender().name());
            row.put("genderLabel", passenger.getGender().getLabel());
            row.put("email", passenger.getEmail());
            row.put("phone", passenger.getPhone());
            row.put("passportNumber", passenger.getPassportNumber());
            row.put("seatNumber", passenger.getSeatNumber());
            row.put("seatClass", passenger.getSeatClass() == null ? null
                    : passenger.getSeatClass().name());
            row.put("ticketPrice", passenger.getTicketPrice());
            passengers.add(row);
        }
        json.put("passengers", passengers);

        List<Map<String, Object>> addOns = new ArrayList<>();
        for (BookingAddOn addOn : booking.getAddOns()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", addOn.getAddOnName());
            row.put("quantity", addOn.getQuantity());
            row.put("unitPrice", addOn.getUnitPrice());
            row.put("amount", addOn.getAmount());
            addOns.add(row);
        }
        json.put("addOns", addOns);

        json.put("payment", booking.getPayment() == null ? null : paymentJson(booking.getPayment()));
        json.put("cancellation", booking.getCancellation() == null ? null
                : cancellationJson(booking.getCancellation()));
        return json;
    }

    private Map<String, Object> paymentJson(Payment payment) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("method", payment.getMethod().name());
        json.put("methodLabel", payment.getMethodLabel());
        json.put("amount", payment.getAmount());
        json.put("status", payment.getStatus().name());
        json.put("statusLabel", payment.getStatus().getLabel());
        json.put("transactionRef", payment.getTransactionRef());
        json.put("maskedDetail", payment.getMaskedDetail());
        json.put("paidAt", iso(payment.getPaidAt()));
        return json;
    }

    private Map<String, Object> cancellationJson(Cancellation cancellation) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("status", cancellation.getStatus().name());
        json.put("statusLabel", cancellation.getStatus().getLabel());
        json.put("refundAmount", cancellation.getRefundAmount());
        json.put("cancellationFee", cancellation.getCancellationFee());
        json.put("reason", cancellation.getReason());
        json.put("requestedAt", iso(cancellation.getRequestedAt()));
        json.put("processedAt", iso(cancellation.getProcessedAt()));
        return json;
    }

    private Map<String, Object> statsJson(DashboardStats stats) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("totalUsers", stats.totalUsers());
        json.put("totalBookings", stats.totalBookings());
        json.put("confirmedBookings", stats.confirmedBookings());
        json.put("cancelledBookings", stats.cancelledBookings());
        json.put("todayBookings", stats.todayBookings());
        json.put("totalFlights", stats.totalFlights());
        json.put("upcomingFlights", stats.upcomingFlights());
        json.put("totalRevenue", stats.totalRevenue());
        json.put("todayRevenue", stats.todayRevenue());
        json.put("totalRefunds", stats.totalRefunds());
        return json;
    }

    private Map<String, Object> routeJson(RouteRevenue route) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("route", route.route());
        json.put("flightNumber", route.flightNumber());
        json.put("bookings", route.bookings());
        json.put("passengers", route.passengers());
        json.put("revenue", route.revenue());
        return json;
    }

    private Map<String, Object> passengerRecordJson(PassengerRecord record) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", record.passengerId());
        json.put("pnr", record.pnr());
        json.put("name", record.passengerName());
        json.put("age", record.age());
        json.put("gender", record.gender().getLabel());
        json.put("email", record.email());
        json.put("phone", record.phone());
        json.put("flightNumber", record.flightNumber());
        json.put("route", record.route());
        json.put("departureTime", iso(record.departureTime()));
        json.put("seatNumber", record.seatNumber());
        json.put("seatClass", record.seatClass() == null ? null : record.seatClass().getLabel());
        json.put("ticketPrice", record.ticketPrice());
        json.put("status", record.bookingStatus().name());
        json.put("statusLabel", record.bookingStatus().getLabel());
        return json;
    }

    private Map<String, Object> cancellationRecordJson(CancellationRecord record) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", record.id());
        json.put("pnr", record.pnr());
        json.put("flightNumber", record.flightNumber());
        json.put("route", record.route());
        json.put("departureTime", iso(record.departureTime()));
        json.put("customerName", record.customerName());
        json.put("refundAmount", record.refundAmount());
        json.put("cancellationFee", record.cancellationFee());
        json.put("reason", record.reason());
        json.put("status", record.status().name());
        json.put("statusLabel", record.status().getLabel());
        json.put("requestedAt", iso(record.requestedAt()));
        json.put("processedAt", iso(record.processedAt()));
        return json;
    }

    // ------------------------------------------------------------------ request helpers

    private PaymentRequest paymentRequest(JsonObject payment) {
        if (payment == null) {
            throw new ApiError(400, "Select a payment method.");
        }
        String methodValue = text(payment, "method", "CREDIT_CARD").toUpperCase(Locale.ROOT);
        PaymentMethod method;
        try {
            method = PaymentMethod.valueOf(methodValue);
        } catch (IllegalArgumentException e) {
            throw new ApiError(400, "Unsupported payment method.");
        }
        return switch (method) {
            case CREDIT_CARD, DEBIT_CARD -> PaymentRequest.card(method,
                    text(payment, "cardNumber", ""),
                    text(payment, "cardHolder", ""),
                    text(payment, "expiry", ""),
                    text(payment, "cvv", ""));
            case NET_BANKING -> PaymentRequest.netBanking(
                    text(payment, "bankName", ""),
                    text(payment, "netBankingUserId", ""));
            case UPI -> PaymentRequest.upi(text(payment, "upiId", ""));
        };
    }

    private JsonObject body(HttpExchange exchange) throws IOException {
        String raw = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (raw.isBlank()) {
            return new JsonObject();
        }
        try {
            JsonElement parsed = JsonParser.parseString(raw);
            if (!parsed.isJsonObject()) {
                throw new ApiError(400, "Request body must be a JSON object.");
            }
            return parsed.getAsJsonObject();
        } catch (ApiError error) {
            throw error;
        } catch (RuntimeException error) {
            throw new ApiError(400, "Invalid JSON request body.");
        }
    }

    private static String text(JsonObject object, String key, String fallback) {
        if (object == null || !object.has(key) || object.get(key).isJsonNull()) {
            return fallback;
        }
        return object.get(key).getAsString();
    }

    private static int intValue(JsonObject object, String key, int fallback) {
        if (object == null || !object.has(key) || object.get(key).isJsonNull()) {
            return fallback;
        }
        return object.get(key).getAsInt();
    }

    private static BigDecimal decimal(JsonObject object, String key) {
        if (object == null || !object.has(key) || object.get(key).isJsonNull()) {
            return BigDecimal.ZERO;
        }
        return object.get(key).getAsBigDecimal();
    }

    private static long parseLong(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ApiError(400, label + " is required.");
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new ApiError(400, label + " must be a number.");
        }
    }

    private static LocalDate parseDate(String value, LocalDate fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new ApiError(400, "Use the date format YYYY-MM-DD.");
        }
    }

    private static LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            throw new ApiError(400, "departureTime is required.");
        }
        try {
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException e) {
            throw new ApiError(400, "Use the departure time format YYYY-MM-DDTHH:MM.");
        }
    }

    private static Gender gender(String value) {
        try {
            return Gender.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Gender.OTHER;
        }
    }

    private static Location location(List<Location> locations, long id) {
        return locations.stream().filter(location -> location.getId() == id).findFirst()
                .orElseThrow(() -> new ApiError(400, "Unknown airport identifier."));
    }

    private Map<String, String> query(HttpExchange exchange) {
        Map<String, String> values = new HashMap<>();
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw == null || raw.isBlank()) {
            return values;
        }
        for (String part : raw.split("&")) {
            String[] pair = part.split("=", 2);
            if (pair.length == 2) {
                values.put(URLDecoder.decode(pair[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(pair[1], StandardCharsets.UTF_8));
            }
        }
        return values;
    }

    private int intQuery(HttpExchange exchange, String key, int fallback) {
        String value = query(exchange).get(key);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String iso(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    private static String duration(int minutes) {
        return minutes / 60 + "h " + String.format("%02d", minutes % 60) + "m";
    }

    private static String cookie(String token, int maxAge) {
        return WebSessions.COOKIE + "=" + token + "; Path=/; HttpOnly; SameSite=Lax; Max-Age=" + maxAge;
    }

    private static String safeMessage(Throwable error) {
        String message = error.getMessage();
        return message == null || message.isBlank() ? error.getClass().getSimpleName() : message;
    }

    // ------------------------------------------------------------------ responses

    private void send(HttpExchange exchange, int status, Object payload) throws IOException {
        byte[] bytes = gson.toJson(payload).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private void sendError(HttpExchange exchange, int status, String message,
                           Map<String, Object> extra) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", message == null ? "Request failed." : message);
        if (extra != null) {
            body.putAll(extra);
        }
        send(exchange, status, body);
    }

    private void sendFile(HttpExchange exchange, Path path, String contentType, String filename)
            throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new ApiError(404, "The requested file is not available.");
        }
        byte[] bytes = Files.readAllBytes(path);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Content-Disposition",
                "attachment; filename=\"" + filename.replace("\"", "") + "\"");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    /** Internal exception that carries an HTTP status and optional response fields. */
    private static final class ApiError extends RuntimeException {
        private final int status;
        private final Map<String, Object> extra;

        ApiError(int status, String message) {
            this(status, message, null);
        }

        ApiError(int status, String message, Map<String, Object> extra) {
            super(message);
            this.status = status;
            this.extra = extra;
        }
    }
}
