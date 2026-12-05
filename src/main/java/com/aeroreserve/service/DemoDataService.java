package com.aeroreserve.service;

import com.aeroreserve.dao.AddOnDAO;
import com.aeroreserve.dao.FlightDAO;
import com.aeroreserve.dao.LocationDAO;
import com.aeroreserve.dao.ReportDAO;
import com.aeroreserve.dao.SeatDAO;
import com.aeroreserve.dao.UserDAO;
import com.aeroreserve.config.Database;
import com.aeroreserve.model.AddOn;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingDraft;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.Gender;
import com.aeroreserve.model.Location;
import com.aeroreserve.model.Passenger;
import com.aeroreserve.model.PaymentMethod;
import com.aeroreserve.model.PaymentRequest;
import com.aeroreserve.model.PaymentResult;
import com.aeroreserve.model.Role;
import com.aeroreserve.model.Seat;
import com.aeroreserve.model.SeatClass;
import com.aeroreserve.model.User;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Creates the demo accounts and a rolling seven-day flight schedule so the application is usable
 * immediately after the first run. The schedule is extended automatically on later starts.
 */
public class DemoDataService {

    private static final int BUSINESS_SEATS = 24;
    private static final int ECONOMY_SEATS = 150;
    private static final int SCHEDULE_DAYS = 7;

    private final AuthService authService;
    private final FlightDAO flightDAO;
    private final SeatDAO seatDAO;
    private final LocationDAO locationDAO;
    private final AddOnDAO addOnDAO;
    private final ReportDAO reportDAO;
    private final UserDAO userDAO;
    private User demoUser;

    public DemoDataService(AuthService authService, FlightDAO flightDAO, SeatDAO seatDAO,
                           LocationDAO locationDAO, AddOnDAO addOnDAO, ReportDAO reportDAO,
                           UserDAO userDAO) {
        this.authService = authService;
        this.flightDAO = flightDAO;
        this.seatDAO = seatDAO;
        this.locationDAO = locationDAO;
        this.addOnDAO = addOnDAO;
        this.reportDAO = reportDAO;
        this.userDAO = userDAO;
    }

    /**
     * Creates documented test accounts if they do not already exist.
     */
    public void seedUsers() {
        if (!userDAO.existsByEmail("admin@aeroreserve.com")) {
            try {
                User admin = authService.createSeedUser("AeroReserve Admin", "admin@aeroreserve.com",
                        "9876543210", "Admin@123".toCharArray(), Role.ADMIN);
                System.out.println("Seeded administrator: " + admin.getEmail());
            } catch (RuntimeException e) {
                System.err.println("Could not seed the administrator: " + e.getMessage());
            }
        }
        demoUser = userDAO.findByEmail("demo@aeroreserve.com").orElse(null);
        if (demoUser == null) {
            try {
                demoUser = authService.createSeedUser("Demo Passenger", "demo@aeroreserve.com",
                        "9876501234", "User@123".toCharArray(), Role.USER);
                System.out.println("Seeded demo passenger: " + demoUser.getEmail());
            } catch (RuntimeException e) {
                System.err.println("Could not seed the demo passenger: " + e.getMessage());
                demoUser = userDAO.findByEmail("demo@aeroreserve.com").orElse(null);
            }
        }
    }

    /**
     * Inserts any missing departures for today through six days ahead. Existing departures and
     * their seat occupancy are never touched.
     */
    public void ensureRollingSchedule() {
        List<Location> locations = locationDAO.findAll();
        Map<String, Location> byCode = new HashMap<>();
        locations.forEach(location -> byCode.put(location.getAirportCode().toUpperCase(), location));

        List<RouteTemplate> templates = routeTemplates();
        LocalDateTime now = LocalDateTime.now();
        int[] inserted = {0};

        Database.inTransaction(connection -> {
            for (int day = 0; day < SCHEDULE_DAYS; day++) {
                for (RouteTemplate template : templates) {
                    Location origin = byCode.get(template.originCode());
                    Location destination = byCode.get(template.destinationCode());
                    if (origin == null || destination == null) {
                        continue;
                    }
                    LocalDateTime departure = LocalDateTime.of(
                            now.toLocalDate().plusDays(day), template.departureTime());
                    if (departure.isBefore(now.plusMinutes(45))) {
                        continue;
                    }
                    if (flightDAO.existsByNumberAndDeparture(connection,
                            template.flightNumber(), departure)) {
                        continue;
                    }
                    Flight flight = new Flight();
                    flight.setFlightNumber(template.flightNumber());
                    flight.setAirline(template.airline());
                    flight.setOrigin(origin);
                    flight.setDestination(destination);
                    flight.setDepartureTime(departure);
                    flight.setArrivalTime(departure.plusMinutes(template.durationMinutes()));
                    flight.setDurationMinutes(template.durationMinutes());
                    flight.setBasePrice(template.basePrice());
                    flight.setBusinessSeats(BUSINESS_SEATS);
                    flight.setEconomySeats(ECONOMY_SEATS);
                    flight.setAvailableSeats(BUSINESS_SEATS + ECONOMY_SEATS);
                    flight.setStatus(com.aeroreserve.model.FlightStatus.SCHEDULED);
                    long id = flightDAO.insert(connection, flight);
                    seatDAO.generateSeatMap(connection, id, BUSINESS_SEATS, ECONOMY_SEATS,
                            template.basePrice());
                    inserted[0]++;
                }
            }
            return null;
        });
        if (inserted[0] > 0) {
            System.out.println("Added " + inserted[0] + " demo departures to the schedule.");
        }
    }

    /**
     * On a brand-new database, completes one real demo booking (pending -> simulated payment ->
     * confirmed) so the admin dashboard and booking history are not empty.
     */
    public void seedSampleBooking(BookingService bookingService, PaymentService paymentService) {
        if (reportDAO.dashboardStats().totalBookings() > 0 || demoUser == null) {
            return;
        }
        try {
            LocalDateTime cutoff = LocalDateTime.now().plusHours(24);
            Optional<Flight> candidate = flightDAO.findUpcoming(100).stream()
                    .filter(flight -> flight.getAvailableSeats() >= 8)
                    .filter(flight -> flight.getDepartureTime().isAfter(cutoff))
                    .filter(flight -> flight.getOriginCode().equals("DEL")
                            && flight.getDestinationCode().equals("BOM"))
                    .findFirst();
            if (candidate.isEmpty()) {
                candidate = flightDAO.findUpcoming(100).stream()
                        .filter(flight -> flight.getAvailableSeats() >= 8)
                        .filter(flight -> flight.getDepartureTime().isAfter(cutoff))
                        .findFirst();
            }
            if (candidate.isEmpty()) {
                return;
            }
            Flight flight = candidate.get();
            List<Seat> seats = seatDAO.findByFlight(flight.getId()).stream()
                    .filter(seat -> seat.isAvailable() && seat.getSeatClass() == SeatClass.ECONOMY)
                    .limit(2)
                    .toList();
            if (seats.size() < 2) {
                return;
            }

            BookingDraft draft = new BookingDraft(flight, 2);
            Passenger first = draft.getPassenger(0);
            first.setFullName(demoUser.getFullName());
            first.setAge(30);
            first.setGender(Gender.MALE);
            first.setEmail(demoUser.getEmail());
            first.setPhone(demoUser.getPhone());
            first.setPassportNumber("P1234567");

            Passenger second = draft.getPassenger(1);
            second.setFullName("Priya Sharma");
            second.setAge(28);
            second.setGender(Gender.FEMALE);
            second.setEmail("priya.sharma@example.com");
            second.setPhone("9812345678");
            second.setPassportNumber("P7654321");

            draft.setContactEmail(demoUser.getEmail());
            draft.setContactPhone(demoUser.getPhone());
            draft.addSeat(seats.get(0));
            draft.addSeat(seats.get(1));

            addOnDAO.findActive().stream()
                    .filter(addOn -> addOn.getCode().equalsIgnoreCase("MEAL"))
                    .findFirst()
                    .ifPresent(addOn -> draft.setAddOn(addOn, true));

            Booking pending = bookingService.createPendingBooking(demoUser, draft);
            PaymentResult result = paymentService.processPayment(pending.getId(),
                    PaymentRequest.card(PaymentMethod.CREDIT_CARD, "4111111111111111",
                            demoUser.getFullName(), "12/30", "123"));
            if (result.success()) {
                System.out.println("Seeded sample booking " + result.booking().getPnr()
                        + " (" + flight.getRouteCodes() + ").");
            }
        } catch (RuntimeException e) {
            System.err.println("Sample booking was not seeded: " + e.getMessage());
        }
    }

    private List<RouteTemplate> routeTemplates() {
        return List.of(
                new RouteTemplate("DEL", "BOM", "AR101", "AeroReserve", LocalTime.of(6, 30), 130, "5499"),
                new RouteTemplate("BOM", "DEL", "AR102", "AeroReserve", LocalTime.of(9, 15), 135, "5799"),
                new RouteTemplate("DEL", "BOM", "SJ201", "SkyJet Airways", LocalTime.of(18, 40), 130, "6199"),
                new RouteTemplate("DEL", "BLR", "BW301", "BlueWings", LocalTime.of(8, 0), 165, "6299"),
                new RouteTemplate("BLR", "DEL", "BW302", "BlueWings", LocalTime.of(17, 30), 170, "6499"),
                new RouteTemplate("BOM", "GOI", "NA401", "Nimbus Air", LocalTime.of(10, 30), 75, "3299"),
                new RouteTemplate("GOI", "BOM", "NA402", "Nimbus Air", LocalTime.of(15, 45), 80, "3499"),
                new RouteTemplate("DEL", "DXB", "HA501", "Horizon Airways", LocalTime.of(21, 0), 210, "14999"),
                new RouteTemplate("DXB", "DEL", "HA502", "Horizon Airways", LocalTime.of(3, 30), 225, "15499"),
                new RouteTemplate("BLR", "SIN", "AR103", "AeroReserve", LocalTime.of(23, 50), 260, "18999"),
                new RouteTemplate("SIN", "BLR", "AR104", "AeroReserve", LocalTime.of(8, 45), 270, "19499"),
                new RouteTemplate("HYD", "CCU", "SJ203", "SkyJet Airways", LocalTime.of(11, 15), 135, "5299"),
                new RouteTemplate("CCU", "HYD", "SJ204", "SkyJet Airways", LocalTime.of(16, 20), 140, "5399"),
                new RouteTemplate("MAA", "DEL", "BW303", "BlueWings", LocalTime.of(7, 40), 155, "5999"),
                new RouteTemplate("DEL", "MAA", "BW304", "BlueWings", LocalTime.of(19, 20), 150, "5899"),
                new RouteTemplate("MAA", "BOM", "NA403", "Nimbus Air", LocalTime.of(14, 10), 110, "4799"),
                new RouteTemplate("BOM", "MAA", "NA404", "Nimbus Air", LocalTime.of(9, 40), 115, "4899")
        );
    }

    public User getDemoUser() {
        return demoUser;
    }

    private record RouteTemplate(String originCode, String destinationCode, String flightNumber,
                                 String airline, LocalTime departureTime, int durationMinutes,
                                 String price) {
        BigDecimal basePrice() {
            return new BigDecimal(price);
        }
    }
}
