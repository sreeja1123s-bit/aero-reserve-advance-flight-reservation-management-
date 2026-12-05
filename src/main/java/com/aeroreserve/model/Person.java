package com.aeroreserve.model;

import com.aeroreserve.utils.Formats;

/**
 * Common identity fields for any person in the system (passenger or registered user).
 * Demonstrates inheritance and shared encapsulation.
 */
public abstract class Person {

    private String fullName;
    private String email;
    private String phone;

    protected Person() {
    }

    protected Person(String fullName, String email, String phone) {
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getInitials() {
        return Formats.initials(fullName);
    }

    public abstract String getDisplayName();
}
