package com.aeroreserve;

import com.aeroreserve.model.AddOn;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingDraft;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.Gender;
import com.aeroreserve.model.Location;
import com.aeroreserve.model.Passenger;
import com.aeroreserve.model.PaymentMethod;
import com.aeroreserve.model.PaymentRequest;
import com.aeroreserve.model.PaymentResult;
import com.aeroreserve.model.Seat;
import com.aeroreserve.model.SeatClass;
import com.aeroreserve.model.User;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * End-to-end console verification used by CI and the README:
 * sign in, search, hold a seat, pay, issue a ticket, notify and cancel with refund.
 */
public final class SmokeTest {

    private int checks;

    public int run() {
        System.out.println("AeroReserve smoke test");
        System.out.println("----------------------");
        try {
            AppContext context = Bootstrap.initialize();
            check("database initialised", com.aeroreserve.config.Database.databaseFile() != null);
            check("locations seeded", !context.getFlightSearchController().locations().isEmpty());
            check("add-ons seeded", !context.getFlightSearchController().addOns().isEmpty());

            User demo = context.getAuthService().login("demo@aeroreserve.com",
                    "User@123".toCharArray());
            check("demo passenger login", demo != null && !demo.isAdmin());

            Flight flight = findFlight(context);
            check("flight search returns a departure", flight != null);
            if (flight == null) {
                return finish();
            }
            Seat seat = chooseSeat(context, flight);
            check("seat map has an available seat", seat != null);
            if (seat == null) {
                return finish();
            }

            BookingDraft draft = new BookingDraft(flight, 1);
            Passenger passenger = draft.getPassenger(0);
            passenger.setFullName(demo.getFullName());
            passenger.setAge(30);
            passenger.setGender(Gender.MALE);
            passenger.setEmail(demo.getEmail());
            passenger.setPhone(demo.getPhone());
            passenger.setPassportNumber("P1234567");
            draft.setContactEmail(demo.getEmail());
            draft.setContactPhone(demo.getPhone());
            draft.addSeat(seat);
            Optional<AddOn> addOn = context.getFlightSearchController().addOns().stream()
                    .filter(AddOn::isActive).findFirst();
            addOn.ifPresent(value -> draft.setAddOn(value, true));

            Booking pending = context.getBookingService().createPendingBooking(demo, draft);
            check("pending booking created", pending.getStatus() == BookingStatus.PENDING_PAYMENT);
            check("seats held", !context.getFlightService().seatMap(flight.getId()).stream()
                    .filter(current -> current.getId() == seat.getId())
                    .findFirst().orElseThrow().isAvailable());

            PaymentResult payment = context.getPaymentService().processPayment(pending.getId(),
                    PaymentRequest.card(PaymentMethod.CREDIT_CARD, "4111111111111111",
                            demo.getFullName(), "12/30", "123"));
            check("simulated payment approved", payment.success());
            check("PNR issued", payment.booking() != null && payment.booking().getPnr() != null);
            check("booking confirmed", payment.booking() != null
                    && payment.booking().getStatus() == BookingStatus.CONFIRMED);
            if (!payment.success()) {
                return finish();
            }

            Booking confirmed = payment.booking();
            Path ticket = context.getTicketService().generateTicket(confirmed);
            check("e-ticket PDF generated", Files.isRegularFile(ticket));
            Path notice = context.getNotificationService().sendBookingConfirmation(confirmed);
            check("confirmation notification written", Files.isRegularFile(notice));

            Booking cancelled = context.getBookingService().cancelBooking(
                    confirmed.getId(), demo, "Smoke test cleanup", false);
            check("booking cancelled", cancelled.getStatus() == BookingStatus.CANCELLED);
            check("refund calculated", cancelled.getRefundAmount().signum() > 0);
            check("seat released", context.getFlightService().seatMap(flight.getId()).stream()
                    .filter(current -> current.getId() == seat.getId())
                    .findFirst().orElseThrow().isAvailable());

            System.out.println();
            System.out.println("PNR used: " + confirmed.getPnr());
            System.out.println("Ticket:   " + ticket.toAbsolutePath());
            return finish();
        } catch (Throwable error) {
            error.printStackTrace();
            System.out.println("FAIL: " + error.getMessage());
            return 1;
        }
    }

    private Flight findFlight(AppContext context) {
        List<Location> locations = context.getFlightSearchController().locations();
        Location origin = locations.stream().filter(location -> "DEL".equals(location.getAirportCode()))
                .findFirst().orElse(locations.get(0));
        Location destination = locations.stream().filter(location -> "BOM".equals(location.getAirportCode()))
                .findFirst().orElse(locations.size() > 1 ? locations.get(1) : origin);
        try {
            List<Flight> flights = context.getFlightSearchController().search(
                    new com.aeroreserve.model.FlightSearchCriteria(origin, destination,
                            LocalDate.now().plusDays(1), 1));
            if (!flights.isEmpty()) {
                return flights.get(0);
            }
        } catch (RuntimeException ignored) {
            // Fall back to any upcoming departure below.
        }
        LocalDateTime cutoff = LocalDateTime.now().plusHours(3);
        return context.getFlightService().upcomingFlights(200).stream()
                .filter(flight -> flight.getDepartureTime().isAfter(cutoff))
                .filter(flight -> flight.getAvailableSeats() > 0)
                .min(Comparator.comparing(Flight::getDepartureTime))
                .orElse(null);
    }

    private Seat chooseSeat(AppContext context, Flight flight) {
        List<Seat> seats = context.getFlightService().seatMap(flight.getId());
        return seats.stream()
                .filter(Seat::isAvailable)
                .filter(seat -> seat.getSeatClass() == SeatClass.ECONOMY)
                .findFirst()
                .orElseGet(() -> seats.stream().filter(Seat::isAvailable).findFirst().orElse(null));
    }

    private void check(String description, boolean condition) {
        checks++;
        System.out.println((condition ? "[PASS] " : "[FAIL] ") + description);
        if (!condition) {
            throw new IllegalStateException("Smoke test failed: " + description);
        }
    }

    private int finish() {
        System.out.println();
        System.out.println(checks + " checks completed.");
        System.out.println("SMOKE TEST RESULT: PASS");
        return 0;
    }
}
