package com.aeroreserve;

import com.aeroreserve.config.Database;
import com.aeroreserve.config.SchemaInitializer;
import com.aeroreserve.model.BookingDraft;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.Gender;
import com.aeroreserve.model.Passenger;
import com.aeroreserve.model.Seat;
import com.aeroreserve.model.SeatClass;
import com.aeroreserve.model.User;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Shared JUnit fixture. Creates a throwaway SQLite database once per test JVM, applies the real
 * schema, seeds the documented demo accounts and builds the rolling flight schedule.
 */
public final class TestSupport {

    private static final AtomicInteger EMAIL_SEQUENCE = new AtomicInteger();

    private static AppContext context;
    private static Path repositoryDirectory;

    private TestSupport() {
    }

    public static synchronized AppContext context() {
        if (context == null) {
            try {
                repositoryDirectory = Files.createTempDirectory("aeroreserve-test-");
                Database.initialize(repositoryDirectory.resolve("aeroreserve-test.db"));
                SchemaInitializer.initialize();
                context = new AppContext();
                context.getDemoDataService().seedUsers();
                context.getDemoDataService().ensureRollingSchedule();
            } catch (Exception e) {
                throw new ExceptionInInitializerError(e);
            }
        }
        return context;
    }

    public static User demoUser() {
        return context().getAuthService().login("demo@aeroreserve.com", "User@123".toCharArray());
    }

    public static User adminUser() {
        return context().getAuthService().login("admin@aeroreserve.com", "Admin@123".toCharArray());
    }

    /** Registers a brand-new passenger so tests never share booking history. */
    public static User newPassenger() {
        int sequence = EMAIL_SEQUENCE.incrementAndGet();
        String email = "test.user." + sequence + "." + System.nanoTime() + "@example.com";
        return context().getAuthService().register("Test Passenger", email,
                "98765432" + String.format("%02d", sequence % 100),
                "Test@1234".toCharArray(), "Test@1234".toCharArray());
    }

    /**
     * Finds a departure far enough in the future to safely test cancellation and with plenty of
     * free seats for the whole test run.
     */
    public static Flight bookableFlight(int passengers) {
        LocalDateTime cutoff = LocalDateTime.now().plusHours(4);
        List<Flight> flights = context().getFlightService().upcomingFlights(400);
        return flights.stream()
                .filter(flight -> flight.getDepartureTime() != null
                        && flight.getDepartureTime().isAfter(cutoff))
                .filter(flight -> flight.getAvailableSeats() >= passengers + 10)
                .filter(flight -> flight.getStatus() == com.aeroreserve.model.FlightStatus.SCHEDULED)
                .min(Comparator.comparing(Flight::getDepartureTime))
                .orElseThrow(() -> new IllegalStateException("No bookable test flight was seeded."));
    }

    public static Flight bookableFlightAfter(int skip, int passengers) {
        LocalDateTime cutoff = LocalDateTime.now().plusHours(4);
        List<Flight> flights = context().getFlightService().upcomingFlights(400).stream()
                .filter(flight -> flight.getDepartureTime() != null
                        && flight.getDepartureTime().isAfter(cutoff))
                .filter(flight -> flight.getAvailableSeats() >= passengers + 10)
                .filter(flight -> flight.getStatus() == com.aeroreserve.model.FlightStatus.SCHEDULED)
                .sorted(Comparator.comparing(Flight::getDepartureTime))
                .toList();
        return flights.get(Math.min(skip, flights.size() - 1));
    }

    public static List<Seat> seats(Flight flight, int count) {
        List<Seat> seats = context().getFlightService().seatMap(flight.getId()).stream()
                .filter(Seat::isAvailable)
                .sorted(Comparator.comparing(Seat::getSeatNumber))
                .limit(count)
                .toList();
        if (seats.size() < count) {
            throw new IllegalStateException("Not enough available seats for the test.");
        }
        return seats;
    }

    public static BookingDraft draft(User user, Flight flight, int passengers) {
        BookingDraft draft = new BookingDraft(flight, passengers);
        for (int i = 0; i < passengers; i++) {
            Passenger passenger = draft.getPassenger(i);
            passenger.setFullName(passengers == 1 ? user.getFullName() : passengerName(i));
            passenger.setAge(28 + i);
            passenger.setGender(i % 2 == 0 ? Gender.MALE : Gender.FEMALE);
            passenger.setEmail(passengers == 1
                    ? user.getEmail()
                    : "traveler." + i + "." + System.nanoTime() + "@example.com");
            passenger.setPhone(user.getPhone());
            passenger.setPassportNumber("P" + (1000000 + i));
        }
        draft.setContactEmail(user.getEmail());
        draft.setContactPhone(user.getPhone());
        for (Seat seat : seats(flight, passengers)) {
            draft.addSeat(seat);
        }
        return draft;
    }

    public static BookingDraft economyDraft(User user, Flight flight, int passengers) {
        BookingDraft draft = new BookingDraft(flight, passengers);
        for (int i = 0; i < passengers; i++) {
            Passenger passenger = draft.getPassenger(i);
            passenger.setFullName("Economy Traveler " + passengerName(i));
            passenger.setAge(30 + i);
            passenger.setGender(Gender.OTHER);
            passenger.setEmail("economy." + i + "." + System.nanoTime() + "@example.com");
            passenger.setPhone("9876500000");
        }
        draft.setContactEmail(user.getEmail());
        draft.setContactPhone(user.getPhone());
        List<Seat> seats = context().getFlightService().seatMap(flight.getId()).stream()
                .filter(Seat::isAvailable)
                .filter(seat -> seat.getSeatClass() == SeatClass.ECONOMY)
                .limit(passengers)
                .toList();
        seats.forEach(draft::addSeat);
        return draft;
    }

    public static Path directory() {
        context();
        return repositoryDirectory;
    }

    private static String passengerName(int index) {
        return switch (index) {
            case 0 -> "One";
            case 1 -> "Two";
            case 2 -> "Three";
            case 3 -> "Four";
            case 4 -> "Five";
            default -> "Six";
        };
    }
}
