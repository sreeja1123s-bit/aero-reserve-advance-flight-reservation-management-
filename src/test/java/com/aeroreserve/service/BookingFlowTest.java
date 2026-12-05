package com.aeroreserve.service;

import com.aeroreserve.AppContext;
import com.aeroreserve.TestSupport;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingDraft;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightSearchCriteria;
import com.aeroreserve.model.Location;
import com.aeroreserve.model.PaymentMethod;
import com.aeroreserve.model.PaymentRequest;
import com.aeroreserve.model.PaymentResult;
import com.aeroreserve.model.RefundQuote;
import com.aeroreserve.model.Seat;
import com.aeroreserve.model.User;
import com.aeroreserve.utils.ValidationException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookingFlowTest {

    private final AppContext context = TestSupport.context();

    @Test
    void searchReturnsScheduledFlightsForRoute() {
        List<Location> locations = context.getFlightSearchController().locations();
        Location delhi = locations.stream().filter(location -> "DEL".equals(location.getAirportCode()))
                .findFirst().orElseThrow();
        Location mumbai = locations.stream().filter(location -> "BOM".equals(location.getAirportCode()))
                .findFirst().orElseThrow();

        List<Flight> flights = context.getFlightSearchController().search(
                new FlightSearchCriteria(delhi, mumbai, LocalDate.now().plusDays(1), 1));

        assertFalse(flights.isEmpty(), "The rolling demo schedule should contain DEL-BOM departures");
        assertTrue(flights.stream().allMatch(flight -> flight.getAvailableSeats() > 0));
    }

    @Test
    void declineKeepsHoldThenRetryConfirmsBookingAndTicket() {
        User user = TestSupport.newPassenger();
        Flight flight = TestSupport.bookableFlightAfter(1, 1);
        BookingDraft draft = TestSupport.draft(user, flight, 1);
        long seatId = draft.getSelectedSeatList().get(0).getId();

        Booking pending = context.getBookingService().createPendingBooking(user, draft);
        assertEquals(BookingStatus.PENDING_PAYMENT, pending.getStatus());
        assertFalse(seatAvailable(flight, seatId), "A pending booking must hold its seat");

        PaymentResult declined = context.getPaymentService().processPayment(pending.getId(),
                PaymentRequest.upi("fail@upi"));
        assertFalse(declined.success());
        assertEquals(BookingStatus.PENDING_PAYMENT,
                context.getBookingService().getBooking(pending.getId()).getStatus());

        PaymentResult approved = context.getPaymentService().processPayment(pending.getId(),
                PaymentRequest.card(PaymentMethod.CREDIT_CARD, "4111111111111111",
                        user.getFullName(), "12/30", "123"));
        assertTrue(approved.success());
        Booking confirmed = approved.booking();
        assertNotNull(confirmed.getPnr());
        assertEquals(BookingStatus.CONFIRMED, confirmed.getStatus());
        assertEquals(BookingStatus.CONFIRMED, context.getBookingService().findByPnr(
                confirmed.getPnr(), user, false).getStatus());

        RefundQuote quote = context.getBookingService().previewCancellation(confirmed);
        assertTrue(quote.allowed());
        assertTrue(quote.refundAmount().signum() > 0);

        Booking cancelled = context.getBookingService().cancelBooking(
                confirmed.getId(), user, "Test cancellation", false);
        assertEquals(BookingStatus.CANCELLED, cancelled.getStatus());
        assertNotNull(cancelled.getCancellation());
        assertTrue(cancelled.getRefundAmount().signum() > 0);
        assertTrue(seatAvailable(flight, seatId), "Cancelling must release the seat");
    }

    @Test
    void cannotBookASeatAlreadyHeld() {
        User first = TestSupport.newPassenger();
        User second = TestSupport.newPassenger();
        Flight flight = TestSupport.bookableFlightAfter(2, 1);

        BookingDraft firstDraft = TestSupport.draft(first, flight, 1);
        Booking held = context.getBookingService().createPendingBooking(first, firstDraft);
        Seat heldSeat = firstDraft.getSelectedSeatList().get(0);

        BookingDraft secondDraft = new BookingDraft(flight, 1);
        secondDraft.getPassenger(0).setFullName(second.getFullName());
        secondDraft.getPassenger(0).setAge(31);
        secondDraft.getPassenger(0).setEmail(second.getEmail());
        secondDraft.getPassenger(0).setPhone(second.getPhone());
        secondDraft.setContactEmail(second.getEmail());
        secondDraft.setContactPhone(second.getPhone());
        secondDraft.addSeat(heldSeat);

        assertThrows(ValidationException.class,
                () -> context.getBookingService().createPendingBooking(second, secondDraft));

        context.getBookingService().cancelBooking(held.getId(), first, "Test cleanup", false);
        assertTrue(seatAvailable(flight, heldSeat.getId()));
    }

    @Test
    void passengerCannotSeeAnotherUsersBooking() {
        User owner = TestSupport.newPassenger();
        User stranger = TestSupport.newPassenger();
        Flight flight = TestSupport.bookableFlightAfter(3, 1);
        BookingDraft draft = TestSupport.draft(owner, flight, 1);
        Booking pending = context.getBookingService().createPendingBooking(owner, draft);

        assertThrows(ValidationException.class,
                () -> context.getBookingService().getBookingForUser(pending.getId(), stranger, false));
        context.getBookingService().cancelBooking(pending.getId(), owner, "Test cleanup", false);
    }

    private boolean seatAvailable(Flight flight, long seatId) {
        return context.getFlightService().seatMap(flight.getId()).stream()
                .filter(seat -> seat.getId() == seatId)
                .findFirst()
                .orElseThrow()
                .isAvailable();
    }
}
