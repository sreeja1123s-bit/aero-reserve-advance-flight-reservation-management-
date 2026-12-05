package com.aeroreserve.model;

import java.time.LocalDateTime;

/**
 * Registered application user. The password hash is the only credential persisted.
 */
public class User extends Person {

    private long id;
    private String passwordHash;
    private Role role = Role.USER;
    private LocalDateTime createdAt;

    public User() {
    }

    public User(String fullName, String email, String phone, Role role) {
        super(fullName, email, phone);
        this.role = role == null ? Role.USER : role;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role == null ? Role.USER : role;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    @Override
    public String getDisplayName() {
        return getFullName();
    }
}
