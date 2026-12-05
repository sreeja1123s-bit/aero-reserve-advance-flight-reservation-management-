package com.aeroreserve.service;

import com.aeroreserve.config.AppConfig;
import com.aeroreserve.config.Database;
import com.aeroreserve.dao.AddOnDAO;
import com.aeroreserve.dao.BookingDAO;
import com.aeroreserve.dao.CancellationDAO;
import com.aeroreserve.dao.FlightDAO;
import com.aeroreserve.dao.LocationDAO;
import com.aeroreserve.dao.ReportDAO;
import com.aeroreserve.dao.SeatDAO;
import com.aeroreserve.dao.UserDAO;
import com.aeroreserve.model.AddOn;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.CancellationRecord;
import com.aeroreserve.model.DashboardStats;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightForm;
import com.aeroreserve.model.FlightStatus;
import com.aeroreserve.model.Location;
import com.aeroreserve.model.PassengerRecord;
import com.aeroreserve.model.RevenuePoint;
import com.aeroreserve.model.RouteRevenue;
import com.aeroreserve.model.User;
import com.aeroreserve.utils.AppException;
import com.aeroreserve.utils.DateTimeUtils;
import com.aeroreserve.utils.Formats;
import com.aeroreserve.utils.ValidationException;
import com.aeroreserve.utils.Validators;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Administrator use-cases: flight/location/ancillary management and reporting.
 */
public class AdminService {

    private final FlightDAO flightDAO;
    private final SeatDAO seatDAO;
    private final LocationDAO locationDAO;
    private final AddOnDAO addOnDAO;
    private final BookingDAO bookingDAO;
    private final CancellationDAO cancellationDAO;
    private final ReportDAO reportDAO;
    private final UserDAO userDAO;

    public AdminService(FlightDAO flightDAO, SeatDAO seatDAO, LocationDAO locationDAO,
                        AddOnDAO addOnDAO, BookingDAO bookingDAO,
                        CancellationDAO cancellationDAO, ReportDAO reportDAO, UserDAO userDAO) {
        this.flightDAO = flightDAO;
        this.seatDAO = seatDAO;
        this.locationDAO = locationDAO;
        this.addOnDAO = addOnDAO;
        this.bookingDAO = bookingDAO;
        this.cancellationDAO = cancellationDAO;
        this.reportDAO = reportDAO;
        this.userDAO = userDAO;
    }

    // ------------------------------------------------------------------ flights

    public List<Flight> listFlights() {
        return flightDAO.findAll();
    }

    public Flight createFlight(FlightForm form) {
        Flight flight = buildFlight(form, true);
        return Database.inTransaction(connection -> {
            if (flightDAO.existsByNumberAndDeparture(connection,
                    flight.getFlightNumber(), flight.getDepartureTime())) {
                throw new ValidationException("A flight with this number and departure time already exists.");
            }
            long id = flightDAO.insert(connection, flight);
            seatDAO.generateSeatMap(connection, id, flight.getBusinessSeats(),
                    flight.getEconomySeats(), flight.getBasePrice());
            return flightDAO.findById(connection, id)
                    .orElseThrow(() -> new AppException("Flight was created but could not be reloaded."));
        });
    }

    public Flight updateFlight(FlightForm form) {
        if (form.id() == null) {
            throw new ValidationException("Select a flight to update.");
        }
        Flight existing = flightDAO.findById(form.id())
                .orElseThrow(() -> new ValidationException("Flight not found."));
        Flight updated = buildFlight(form, false);
        boolean hasBookings = flightDAO.hasAnyBookings(existing.getId());
        boolean capacityChanged = existing.getBusinessSeats() != updated.getBusinessSeats()
                || existing.getEconomySeats() != updated.getEconomySeats();
        boolean fareChanged = existing.getBasePrice().compareTo(updated.getBasePrice()) != 0;

        if (hasBookings && capacityChanged) {
            throw new ValidationException(
                    "Seat capacity cannot be changed because this flight already has bookings.");
        }
        if (hasBookings && fareChanged) {
            throw new ValidationException(
                    "Base fare cannot be changed because this flight already has bookings.");
        }
        updated.setAvailableSeats(existing.getAvailableSeats());

        return Database.inTransaction(connection -> {
            boolean timeOrNumberChanged = !existing.getFlightNumber().equals(updated.getFlightNumber())
                    || !existing.getDepartureTime().equals(updated.getDepartureTime());
            if (timeOrNumberChanged && flightDAO.existsByNumberAndDeparture(connection,
                    updated.getFlightNumber(), updated.getDepartureTime())) {
                throw new ValidationException("Another flight already uses this number and departure time.");
            }
            flightDAO.update(connection, updated);
            if (!hasBookings && (capacityChanged || fareChanged)) {
                seatDAO.generateSeatMap(connection, updated.getId(), updated.getBusinessSeats(),
                        updated.getEconomySeats(), updated.getBasePrice());
            }
            return flightDAO.findById(connection, updated.getId())
                    .orElseThrow(() -> new AppException("Flight was updated but could not be reloaded."));
        });
    }

    public void deleteFlight(long flightId) {
        if (flightDAO.hasAnyBookings(flightId)) {
            throw new ValidationException(
                    "This flight has booking history and cannot be deleted. Cancel the flight status instead.");
        }
        Database.inTransaction(connection -> {
            flightDAO.delete(connection, flightId);
            return null;
        });
    }

    private Flight buildFlight(FlightForm form, boolean creating) {
        if (form == null) {
            throw new ValidationException("Enter flight details.");
        }
        String flightNumber = Validators.flightNumber(form.flightNumber());
        String airline = Validators.requireText(form.airline(), "Airline");
        if (airline.length() < 2 || airline.length() > 60) {
            throw new ValidationException("Airline name must be between 2 and 60 characters.");
        }
        Location origin = locationDAO.findById(form.originId())
                .orElseThrow(() -> new ValidationException("Select a valid origin."));
        Location destination = locationDAO.findById(form.destinationId())
                .orElseThrow(() -> new ValidationException("Select a valid destination."));
        if (origin.getId() == destination.getId()) {
            throw new ValidationException("Origin and destination must be different.");
        }
        LocalDateTime departure = form.departureTime();
        if (departure == null) {
            throw new ValidationException("Select a departure date and time.");
        }
        if (creating && !departure.isAfter(LocalDateTime.now())) {
            throw new ValidationException("New flights must depart in the future.");
        }
        int duration = form.durationMinutes();
        if (duration < 15 || duration > 1440) {
            throw new ValidationException("Duration must be between 15 minutes and 24 hours.");
        }
        BigDecimal basePrice = form.basePrice() == null ? BigDecimal.ZERO : form.basePrice()
                .setScale(2, RoundingMode.HALF_UP);
        if (basePrice.signum() <= 0 || basePrice.compareTo(new BigDecimal("1000000")) > 0) {
            throw new ValidationException("Base fare must be between 0.01 and 1,000,000.");
        }
        int businessSeats = form.businessSeats();
        int economySeats = form.economySeats();
        if (businessSeats < 0 || businessSeats > 120) {
            throw new ValidationException("Business seats must be between 0 and 120.");
        }
        if (economySeats < 0 || economySeats > 600) {
            throw new ValidationException("Economy seats must be between 0 and 600.");
        }
        if (businessSeats + economySeats < 1) {
            throw new ValidationException("The flight must have at least one seat.");
        }

        Flight flight = new Flight();
        flight.setId(form.id() == null ? 0 : form.id());
        flight.setFlightNumber(flightNumber);
        flight.setAirline(airline.trim());
        flight.setOrigin(origin);
        flight.setDestination(destination);
        flight.setDepartureTime(departure);
        flight.setArrivalTime(departure.plusMinutes(duration));
        flight.setDurationMinutes(duration);
        flight.setBasePrice(basePrice);
        flight.setBusinessSeats(businessSeats);
        flight.setEconomySeats(economySeats);
        flight.setAvailableSeats(businessSeats + economySeats);
        flight.setStatus(form.status() == null ? FlightStatus.SCHEDULED : form.status());
        return flight;
    }

    // ------------------------------------------------------------------ locations

    public List<Location> listLocations() {
        return locationDAO.findAll();
    }

    public Location createLocation(String city, String code, String country) {
        Location location = new Location(requireCity(city), Validators.airportCode(code),
                requireCountry(country));
        locationDAO.insert(location);
        return location;
    }

    public Location updateLocation(Location location) {
        if (location == null || location.getId() <= 0) {
            throw new ValidationException("Select a location to update.");
        }
        location.setCity(requireCity(location.getCity()));
        location.setAirportCode(Validators.airportCode(location.getAirportCode()));
        location.setCountry(requireCountry(location.getCountry()));
        locationDAO.update(location);
        return location;
    }

    public void deleteLocation(long locationId) {
        if (locationDAO.isUsedByFlight(locationId)) {
            throw new ValidationException("This location is used by one or more flights and cannot be deleted.");
        }
        locationDAO.delete(locationId);
    }

    private String requireCity(String city) {
        String value = Validators.requireText(city, "City");
        if (value.length() < 2 || value.length() > 60) {
            throw new ValidationException("City must be between 2 and 60 characters.");
        }
        return value;
    }

    private String requireCountry(String country) {
        String value = Validators.requireText(country, "Country");
        if (value.length() < 2 || value.length() > 60) {
            throw new ValidationException("Country must be between 2 and 60 characters.");
        }
        return value;
    }

    // ------------------------------------------------------------------ add-ons

    public List<AddOn> listAddOns() {
        return addOnDAO.findAll();
    }

    public AddOn createAddOn(String code, String name, String description, BigDecimal price,
                             boolean perPassenger, boolean active) {
        AddOn addOn = new AddOn();
        addOn.setCode(requireAddOnCode(code));
        addOn.setName(Validators.requireText(name, "Service name"));
        addOn.setDescription(Validators.requireText(description, "Description"));
        addOn.setPrice(requireAddOnPrice(price));
        addOn.setPerPassenger(perPassenger);
        addOn.setActive(active);
        addOnDAO.insert(addOn);
        return addOn;
    }

    public AddOn updateAddOn(AddOn addOn) {
        if (addOn == null || addOn.getId() <= 0) {
            throw new ValidationException("Select a service to update.");
        }
        addOn.setCode(requireAddOnCode(addOn.getCode()));
        addOn.setName(Validators.requireText(addOn.getName(), "Service name"));
        addOn.setDescription(Validators.requireText(addOn.getDescription(), "Description"));
        addOn.setPrice(requireAddOnPrice(addOn.getPrice()));
        addOnDAO.update(addOn);
        return addOn;
    }

    private String requireAddOnCode(String code) {
        String value = Validators.requireText(code, "Service code").toUpperCase(Locale.ROOT);
        if (!value.matches("[A-Z0-9_]{2,20}")) {
            throw new ValidationException("Service code must be 2-20 letters, digits or underscores.");
        }
        return value;
    }

    private BigDecimal requireAddOnPrice(BigDecimal price) {
        if (price == null || price.signum() < 0) {
            throw new ValidationException("Service price cannot be negative.");
        }
        return price.setScale(2, RoundingMode.HALF_UP);
    }

    // ------------------------------------------------------------------ reports

    public DashboardStats dashboardStats() {
        return reportDAO.dashboardStats();
    }

    public List<RevenuePoint> revenueLastDays(int days) {
        return reportDAO.revenueLastDays(days);
    }

    public List<RouteRevenue> routeRevenue() {
        return reportDAO.routeRevenue();
    }

    public List<PassengerRecord> passengerRecords() {
        return reportDAO.passengerRecords();
    }

    public List<CancellationRecord> cancellationRecords() {
        return cancellationDAO.findAllRecords();
    }

    public List<Booking> listBookings(String query, BookingStatus status) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return bookingDAO.findAll().stream()
                .filter(booking -> status == null || booking.getStatus() == status)
                .filter(booking -> needle.isEmpty()
                        || booking.getPnrDisplay().toLowerCase(Locale.ROOT).contains(needle)
                        || (booking.getCustomerName() != null
                        && booking.getCustomerName().toLowerCase(Locale.ROOT).contains(needle))
                        || booking.getFlightNumber().toLowerCase(Locale.ROOT).contains(needle)
                        || booking.getRoute().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    public List<User> listUsers() {
        return userDAO.findAll();
    }

    /**
     * Exports booking history to a UTF-8 CSV (with BOM so Excel renders the rupee-friendly data
     * cleanly). Returns the path written.
     */
    public Path exportBookingsCsv(Path target) {
        List<Booking> bookings = bookingDAO.findAll();
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("PNR,Customer,Email,Flight,Route,Departure,Passengers,Seats,Status,"
                + "Base Fare,Taxes,Add-ons,Total,Payment Reference,Booked At,Refund\n");
        for (Booking booking : bookings) {
            csv.append(csv(booking.getPnrDisplay())).append(',')
                    .append(csv(booking.getCustomerName())).append(',')
                    .append(csv(booking.getCustomerEmail())).append(',')
                    .append(csv(booking.getFlightNumber())).append(',')
                    .append(csv(booking.getRoute())).append(',')
                    .append(csv(Formats.dateTime(booking.getDepartureTime()))).append(',')
                    .append(booking.getPassengerCount()).append(',')
                    .append(csv(booking.getSeatNumbers())).append(',')
                    .append(csv(booking.getStatusLabel())).append(',')
                    .append(booking.getBaseFare()).append(',')
                    .append(booking.getTaxes()).append(',')
                    .append(booking.getAddOnTotal()).append(',')
                    .append(booking.getTotalAmount()).append(',')
                    .append(csv(booking.getPayment() == null ? "" : booking.getPayment().getTransactionRef())).append(',')
                    .append(csv(Formats.dateTime(booking.getCreatedAt()))).append(',')
                    .append(booking.getRefundAmount())
                    .append('\n');
        }
        try {
            Path file = target;
            if (file == null) {
                file = AppConfig.reportsDirectory().resolve("bookings-"
                        + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
                        .format(LocalDateTime.now()) + ".csv");
            }
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            Files.writeString(file, csv.toString(), StandardCharsets.UTF_8);
            return file;
        } catch (IOException e) {
            throw new AppException("Unable to export bookings report: " + e.getMessage(), e);
        }
    }

    private String csv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }

    public String exportSummaryLine() {
        DashboardStats stats = dashboardStats();
        return "AeroReserve report generated " + Formats.dateTime(DateTimeUtils.now())
                + " | bookings=" + stats.totalBookings()
                + " | confirmed=" + stats.confirmedBookings()
                + " | revenue=" + Formats.moneyPlain(stats.totalRevenue());
    }
}
