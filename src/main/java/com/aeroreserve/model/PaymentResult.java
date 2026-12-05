package com.aeroreserve.model;

/**
 * Outcome of a simulated payment attempt.
 */
public record PaymentResult(boolean success, String message, Booking booking, Payment payment) {

    public static PaymentResult success(String message, Booking booking, Payment payment) {
        return new PaymentResult(true, message, booking, payment);
    }

    public static PaymentResult failure(String message, Booking booking, Payment payment) {
        return new PaymentResult(false, message, booking, payment);
    }
}
