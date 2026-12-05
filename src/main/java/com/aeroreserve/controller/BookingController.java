package com.aeroreserve.controller;

import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingDraft;
import com.aeroreserve.model.PaymentRequest;
import com.aeroreserve.model.PaymentResult;
import com.aeroreserve.model.RefundQuote;
import com.aeroreserve.model.User;
import com.aeroreserve.service.BookingService;
import com.aeroreserve.service.NotificationService;
import com.aeroreserve.service.PaymentService;
import com.aeroreserve.service.TicketService;
import com.aeroreserve.utils.AppException;

import java.nio.file.Path;
import java.util.List;

/**
 * Orchestrates the passenger booking workflow for the Swing wizard and booking history screen.
 */
public class BookingController {

    private final BookingService bookingService;
    private final PaymentService paymentService;
    private final TicketService ticketService;
    private final NotificationService notificationService;

    public BookingController(BookingService bookingService, PaymentService paymentService,
                             TicketService ticketService, NotificationService notificationService) {
        this.bookingService = bookingService;
        this.paymentService = paymentService;
        this.ticketService = ticketService;
        this.notificationService = notificationService;
    }

    public Booking createPendingBooking(User user, BookingDraft draft) {
        return bookingService.createPendingBooking(user, draft);
    }

    public PaymentResult pay(long bookingId, PaymentRequest request) {
        return paymentService.processPayment(bookingId, request);
    }

    public Booking cancel(long bookingId, User user, String reason, boolean admin) {
        return bookingService.cancelBooking(bookingId, user, reason, admin);
    }

    public Booking getBookingForUser(long bookingId, User user, boolean admin) {
        return bookingService.getBookingForUser(bookingId, user, admin);
    }

    public List<Booking> listUserBookings(User user) {
        return bookingService.getUserBookings(user.getId());
    }

    public Booking findByPnr(String pnr, User user, boolean admin) {
        return bookingService.findByPnr(pnr, user, admin);
    }

    public RefundQuote previewRefund(Booking booking) {
        return bookingService.previewCancellation(booking);
    }

    public Path generateTicket(Booking booking) {
        return ticketService.generateTicket(booking);
    }

    public boolean openTicket(Path path) {
        return ticketService.openTicket(path);
    }

    public Path sendConfirmation(Booking booking) {
        return notificationService.sendBookingConfirmation(booking);
    }

    public Path sendCancellation(Booking booking) {
        return notificationService.sendCancellationNotice(booking);
    }

    public int expirePendingBookings() {
        return bookingService.expirePendingBookings();
    }

    /**
     * Notification delivery is simulated; a failure must never block a confirmed booking.
     */
    public Path trySendConfirmation(Booking booking) {
        try {
            return sendConfirmation(booking);
        } catch (AppException e) {
            return null;
        }
    }
}
