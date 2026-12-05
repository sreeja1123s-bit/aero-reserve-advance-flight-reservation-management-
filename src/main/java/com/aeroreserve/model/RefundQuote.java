package com.aeroreserve.model;

import java.math.BigDecimal;

/**
 * Preview of the refund a cancellation would produce.
 */
public record RefundQuote(
        boolean allowed,
        BigDecimal refundAmount,
        BigDecimal cancellationFee,
        double refundRate,
        String message) {
}
