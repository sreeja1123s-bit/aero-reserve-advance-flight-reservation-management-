package com.aeroreserve.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Validated input for creating or editing a flight from the admin dashboard.
 */
public record FlightForm(
        Long id,
        String flightNumber,
        String airline,
        long originId,
        long destinationId,
        LocalDateTime departureTime,
        int durationMinutes,
        BigDecimal basePrice,
        int businessSeats,
        int economySeats,
        FlightStatus status) {
}
