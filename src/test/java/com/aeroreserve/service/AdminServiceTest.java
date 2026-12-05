package com.aeroreserve.service;

import com.aeroreserve.TestSupport;
import com.aeroreserve.model.AddOn;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingDraft;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightForm;
import com.aeroreserve.model.FlightStatus;
import com.aeroreserve.model.Location;
import com.aeroreserve.model.PaymentMethod;
import com.aeroreserve.model.PaymentRequest;
import com.aeroreserve.model.User;
import com.aeroreserve.utils.ValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminServiceTest {

    private final com.aeroreserve.AppContext context = TestSupport.context();
    private final AdminService adminService = context.getAdminService();

    @Test
    void createsUpdatesAndDeletesEmptyFlight() {
        List<Location> locations = adminService.listLocations();
        Location origin = locations.get(0);
        Location destination = locations.stream()
                .filter(location -> location.getId() != origin.getId()).findFirst().orElseThrow();
        String number = "TS" + (System.nanoTime() % 100000);

        FlightForm form = new FlightForm(null, number, "Test Air", origin.getId(),
                destination.getId(), LocalDateTime.now().plusDays(10), 95,
                new BigDecimal("4500.00"), 4, 20, FlightStatus.SCHEDULED);
        Flight created = adminService.createFlight(form);
        assertNotNull(created.getId());
        assertEquals(number, created.getFlightNumber());
        assertEquals(24, created.getTotalSeats());
        assertEquals(24, context.getFlightService().seatMap(created.getId()).size());

        FlightForm updated = new FlightForm(created.getId(), number, "Test Air",
                origin.getId(), destination.getId(), created.getDepartureTime(), 100,
                new BigDecimal("4700.00"), 6, 24, FlightStatus.SCHEDULED);
        Flight saved = adminService.updateFlight(updated);
        assertEquals(30, saved.getTotalSeats());
        assertEquals(30, context.getFlightService().seatMap(saved.getId()).size());

        adminService.deleteFlight(saved.getId());
        assertTrue(adminService.listFlights().stream()
                .noneMatch(flight -> flight.getId() == saved.getId()));
    }

    @Test
    void rejectsDuplicateDeparture() {
        List<Flight> flights = adminService.listFlights();
        Flight existing = flights.get(0);
        FlightForm duplicate = new FlightForm(null, existing.getFlightNumber(), "Test Air",
                existing.getOrigin().getId(), existing.getDestination().getId(),
                existing.getDepartureTime(),
                90, new BigDecimal("5000.00"), 2, 10, FlightStatus.SCHEDULED);
        assertThrows(ValidationException.class, () -> adminService.createFlight(duplicate));
    }

    @Test
    void rejectsInvalidFlightCapacityAndRoute() {
        List<Location> locations = adminService.listLocations();
        Location location = locations.get(0);
        FlightForm sameRoute = new FlightForm(null, "BAD1", "Test Air", location.getId(),
                location.getId(), LocalDateTime.now().plusDays(4), 90,
                new BigDecimal("5000.00"), 2, 10, FlightStatus.SCHEDULED);
        assertThrows(ValidationException.class, () -> adminService.createFlight(sameRoute));

        Location other = locations.get(1);
        FlightForm noSeats = new FlightForm(null, "BAD2", "Test Air", location.getId(),
                other.getId(), LocalDateTime.now().plusDays(4), 90,
                new BigDecimal("5000.00"), 0, 0, FlightStatus.SCHEDULED);
        assertThrows(ValidationException.class, () -> adminService.createFlight(noSeats));
    }

    @Test
    void dashboardStatsRevenueAndCsvExportReflectConfirmedBooking() {
        User user = TestSupport.newPassenger();
        Flight flight = TestSupport.bookableFlightAfter(4, 1);
        BookingDraft draft = TestSupport.economyDraft(user, flight, 1);
        List<AddOn> addOns = context.getFlightSearchController().addOns();
        if (!addOns.isEmpty()) {
            draft.setAddOn(addOns.get(0), true);
        }
        Booking pending = context.getBookingService().createPendingBooking(user, draft);
        var result = context.getPaymentService().processPayment(pending.getId(),
                PaymentRequest.card(PaymentMethod.CREDIT_CARD, "4111111111111111",
                        user.getFullName(), "12/30", "123"));
        assertTrue(result.success());

        assertTrue(adminService.dashboardStats().totalBookings() >= 1);
        assertTrue(adminService.dashboardStats().confirmedBookings() >= 1);
        assertTrue(adminService.routeRevenue().stream()
                .anyMatch(route -> route.flightNumber().equals(flight.getFlightNumber())));
        assertTrue(adminService.passengerRecords().stream()
                .anyMatch(record -> record.pnr().equals(result.booking().getPnr())));

        Path csv = adminService.exportBookingsCsv(TestSupport.directory().resolve("bookings.csv"));
        try {
            assertTrue(Files.isRegularFile(csv));
            String content = Files.readString(csv);
            assertTrue(content.contains(result.booking().getPnr()));
        } catch (Exception e) {
            throw new AssertionError("CSV export should be readable", e);
        }

        context.getBookingService().cancelBooking(result.booking().getId(), user,
                "Test cleanup", true);
    }

    @Test
    void refusesToDeleteFlightWithBookingHistory() {
        User user = TestSupport.newPassenger();
        Flight flight = TestSupport.bookableFlightAfter(5, 1);
        BookingDraft draft = TestSupport.economyDraft(user, flight, 1);
        Booking pending = context.getBookingService().createPendingBooking(user, draft);
        context.getPaymentService().processPayment(pending.getId(),
                PaymentRequest.card(PaymentMethod.CREDIT_CARD, "4111111111111111",
                        user.getFullName(), "12/30", "123"));

        assertThrows(ValidationException.class, () -> adminService.deleteFlight(flight.getId()));

        assertThrows(ValidationException.class, () -> adminService.updateFlight(
                new FlightForm(flight.getId(), flight.getFlightNumber(), flight.getAirline(),
                        flight.getOrigin().getId(), flight.getDestination().getId(),
                        flight.getDepartureTime(),
                        flight.getDurationMinutes(), flight.getBasePrice(),
                        flight.getBusinessSeats() + 2, flight.getEconomySeats(),
                        FlightStatus.SCHEDULED)));
    }
}
