package com.aeroreserve.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Flattened cancellation record for the administrator audit view.
 */
public record CancellationRecord(
        long id,
        String pnr,
        String flightNumber,
        String route,
        LocalDateTime departureTime,
        String customerName,
        BigDecimal refundAmount,
        BigDecimal cancellationFee,
        String reason,
        CancellationStatus status,
        LocalDateTime requestedAt,
        LocalDateTime processedAt) {
}
