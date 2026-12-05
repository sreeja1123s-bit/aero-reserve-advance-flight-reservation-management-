package com.aeroreserve.model;

public enum BookingStatus {
    PENDING_PAYMENT("Payment pending"),
    CONFIRMED("Confirmed"),
    CANCELLED("Cancelled"),
    EXPIRED("Expired");

    private final String label;

    BookingStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isActive() {
        return this == PENDING_PAYMENT || this == CONFIRMED;
    }

    @Override
    public String toString() {
        return label;
    }
}
