package com.aeroreserve.model;

public enum PaymentStatus {
    PENDING("Pending"),
    SUCCESS("Successful"),
    FAILED("Failed");

    private final String label;

    PaymentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public String getDbValue() {
        return name();
    }

    @Override
    public String toString() {
        return label;
    }
}
