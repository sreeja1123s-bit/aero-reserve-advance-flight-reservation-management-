package com.aeroreserve.model;

/**
 * Application access level.
 */
public enum Role {
    USER("Passenger"),
    ADMIN("Administrator");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
