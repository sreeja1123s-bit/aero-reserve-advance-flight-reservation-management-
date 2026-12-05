package com.aeroreserve.model;

import java.math.BigDecimal;

/**
 * A physical seat on a flight. Availability is updated with a conditional SQL statement so two
 * concurrent bookings can never reserve the same seat.
 */
public class Seat {

    private long id;
    private long flightId;
    private String seatNumber;
    private SeatClass seatClass = SeatClass.ECONOMY;
    private BigDecimal price = BigDecimal.ZERO;
    private boolean available = true;

    public Seat() {
    }

    public Seat(String seatNumber, SeatClass seatClass, BigDecimal price, boolean available) {
        this.seatNumber = seatNumber;
        this.seatClass = seatClass;
        this.price = price;
        this.available = available;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getFlightId() {
        return flightId;
    }

    public void setFlightId(long flightId) {
        this.flightId = flightId;
    }

    public String getSeatNumber() {
        return seatNumber;
    }

    public void setSeatNumber(String seatNumber) {
        this.seatNumber = seatNumber;
    }

    public SeatClass getSeatClass() {
        return seatClass;
    }

    public void setSeatClass(SeatClass seatClass) {
        this.seatClass = seatClass == null ? SeatClass.ECONOMY : seatClass;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price == null ? BigDecimal.ZERO : price;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public int getRow() {
        if (seatNumber == null) return 0;
        String digits = seatNumber.replaceAll("\\D", "");
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public String getColumn() {
        if (seatNumber == null) return "";
        return seatNumber.replaceAll("\\d", "");
    }

    public boolean isBusiness() {
        return seatClass == SeatClass.BUSINESS;
    }

    public String getCabinLabel() {
        return seatClass == null ? "" : seatClass.getLabel();
    }
}
