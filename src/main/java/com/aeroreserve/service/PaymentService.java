package com.aeroreserve.service;

import com.aeroreserve.config.AppConfig;
import com.aeroreserve.config.Database;
import com.aeroreserve.dao.BookingDAO;
import com.aeroreserve.dao.PaymentDAO;
import com.aeroreserve.dao.SeatDAO;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.Payment;
import com.aeroreserve.model.PaymentMethod;
import com.aeroreserve.model.PaymentRequest;
import com.aeroreserve.model.PaymentResult;
import com.aeroreserve.model.PaymentStatus;
import com.aeroreserve.utils.DateTimeUtils;
import com.aeroreserve.utils.PnrGenerator;
import com.aeroreserve.utils.ValidationException;
import com.aeroreserve.utils.Validators;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Simulated payment gateway.
 *
 * <p>No real card data is transmitted or stored. Test inputs are validated exactly like a real
 * checkout (Luhn, expiry, CVV) and one deterministic decline path is provided so the failure and
 * retry workflow can be demonstrated.</p>
 */
public class PaymentService {

    private final BookingDAO bookingDAO;
    private final PaymentDAO paymentDAO;
    private final SeatDAO seatDAO;

    public PaymentService(BookingDAO bookingDAO, PaymentDAO paymentDAO, SeatDAO seatDAO) {
        this.bookingDAO = bookingDAO;
        this.paymentDAO = paymentDAO;
        this.seatDAO = seatDAO;
    }

    /**
     * Validates the simulated payment input, records the attempt, and on success assigns the PNR
     * and confirms the booking.
     */
    public PaymentResult processPayment(long bookingId, PaymentRequest request) {
        if (request == null || request.method() == null) {
            throw new ValidationException("Select a payment method.");
        }
        Booking booking = bookingDAO.findById(bookingId)
                .orElseThrow(() -> new ValidationException("Booking not found."));
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            throw new ValidationException("This booking has already been paid.");
        }
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new ValidationException("This booking is no longer awaiting payment.");
        }
        if (booking.getCreatedAt() != null && booking.getCreatedAt()
                .plusMinutes(AppConfig.pendingHoldMinutes()).isBefore(LocalDateTime.now())) {
            expireBooking(booking);
            Booking refreshed = bookingDAO.findById(bookingId).orElse(booking);
            return PaymentResult.failure(
                    "The 15-minute payment window expired. Your seats have been released.",
                    refreshed, null);
        }
        if (booking.getTotalAmount().signum() <= 0) {
            throw new ValidationException("The payable amount must be greater than zero.");
        }

        validateRequest(request);
        boolean declined = isSimulatedDecline(request);

        String reference = "TXN" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                .format(LocalDateTime.now()) + UUID.randomUUID().toString()
                .substring(0, 6).toUpperCase();

        Payment payment = new Payment();
        payment.setBookingId(bookingId);
        payment.setMethod(request.method());
        payment.setAmount(booking.getTotalAmount());
        payment.setTransactionRef(reference);
        payment.setMaskedDetail(request.maskedDetail());
        payment.setCreatedAt(DateTimeUtils.now());

        if (declined) {
            payment.setStatus(PaymentStatus.FAILED);
            Database.inTransaction(connection -> {
                paymentDAO.insert(connection, payment);
                return null;
            });
            Booking refreshed = bookingDAO.findById(bookingId).orElse(booking);
            return PaymentResult.failure(
                    "Payment declined by the simulated bank. No amount was charged. You can retry with another method.",
                    refreshed, payment);
        }

        String pnr = Database.inTransaction(connection -> {
            String generated = generateUniquePnr(connection);
            if (!bookingDAO.confirmWithPnr(connection, bookingId, generated)) {
                throw new ValidationException("This booking is no longer awaiting payment.");
            }
            payment.setStatus(PaymentStatus.SUCCESS);
            payment.setPaidAt(DateTimeUtils.now());
            paymentDAO.insert(connection, payment);
            return generated;
        });

        Booking confirmed = bookingDAO.findById(bookingId)
                .orElseThrow(() -> new ValidationException("Payment succeeded but the booking could not be loaded."));
        return PaymentResult.success("Payment successful. PNR " + pnr + " confirmed.", confirmed, payment);
    }

    private void expireBooking(Booking booking) {
        Database.inTransaction(connection -> {
            boolean changed = bookingDAO.updateStatus(connection, booking.getId(),
                    BookingStatus.PENDING_PAYMENT, BookingStatus.EXPIRED);
            if (changed) {
                seatDAO.releaseByBooking(connection, booking.getId(), booking.getFlightId());
            }
            return null;
        });
    }

    private String generateUniquePnr(java.sql.Connection connection) throws Exception {
        for (int attempt = 0; attempt < 25; attempt++) {
            String candidate = PnrGenerator.generate();
            if (!bookingDAO.existsPnr(connection, candidate)) {
                return candidate;
            }
        }
        throw new ValidationException("Unable to allocate a booking reference. Please try again.");
    }

    private void validateRequest(PaymentRequest request) {
        switch (request.method()) {
            case CREDIT_CARD, DEBIT_CARD -> {
                Validators.cardNumber(request.cardNumber());
                Validators.cardHolder(request.cardHolder());
                Validators.expiry(request.expiry());
                Validators.cvv(request.cvv());
            }
            case NET_BANKING -> {
                Validators.requireText(request.bankName(), "Bank");
                Validators.netBankingUser(request.netBankingUserId());
            }
            case UPI -> Validators.upiId(request.upiId());
        }
    }

    /**
     * Deterministic failure triggers for classroom demonstrations:
     * card ending 0002, UPI {@code fail@upi}, or net-banking user {@code failuser}.
     */
    private boolean isSimulatedDecline(PaymentRequest request) {
        return switch (request.method()) {
            case CREDIT_CARD, DEBIT_CARD -> {
                String digits = request.cardNumber().replaceAll("\\s+", "");
                yield digits.endsWith("0002");
            }
            case UPI -> "fail@upi".equalsIgnoreCase(request.upiId().trim());
            case NET_BANKING -> "failuser".equalsIgnoreCase(request.netBankingUserId().trim());
        };
    }

    public PaymentStatus latestStatus(long bookingId) {
        return paymentDAO.findLatestByBookingId(bookingId)
                .map(Payment::getStatus)
                .orElse(PaymentStatus.PENDING);
    }

    public PaymentMethod methodForTest() {
        return PaymentMethod.CREDIT_CARD;
    }
}
