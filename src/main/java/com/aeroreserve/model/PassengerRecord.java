package com.aeroreserve.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Flattened passenger record for the administrator passenger register.
 */
public record PassengerRecord(
        long passengerId,
        String pnr,
        String passengerName,
        int age,
        Gender gender,
        String email,
        String phone,
        String flightNumber,
        String route,
        LocalDateTime departureTime,
        String seatNumber,
        SeatClass seatClass,
        BigDecimal ticketPrice,
        BookingStatus bookingStatus) {
}
