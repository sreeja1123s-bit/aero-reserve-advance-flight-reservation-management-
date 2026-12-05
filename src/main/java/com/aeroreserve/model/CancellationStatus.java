package com.aeroreserve.model;

public enum CancellationStatus {
    PROCESSED("Processed"),
    REJECTED("Rejected");

    private final String label;

    CancellationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
