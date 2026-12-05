package com.aeroreserve.model;

import java.math.BigDecimal;

/**
 * Snapshot of an add-on selected for a booking. Name and price are copied so historical tickets
 * remain correct even if the catalogue changes later.
 */
public class BookingAddOn {

    private long id;
    private long bookingId;
    private long addOnId;
    private String addOnName;
    private int quantity;
    private BigDecimal unitPrice = BigDecimal.ZERO;
    private BigDecimal amount = BigDecimal.ZERO;

    public BookingAddOn() {
    }

    public BookingAddOn(long addOnId, String addOnName, int quantity, BigDecimal unitPrice) {
        this.addOnId = addOnId;
        this.addOnName = addOnName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.amount = unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getBookingId() {
        return bookingId;
    }

    public void setBookingId(long bookingId) {
        this.bookingId = bookingId;
    }

    public long getAddOnId() {
        return addOnId;
    }

    public void setAddOnId(long addOnId) {
        this.addOnId = addOnId;
    }

    public String getAddOnName() {
        return addOnName;
    }

    public void setAddOnName(String addOnName) {
        this.addOnName = addOnName;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice == null ? BigDecimal.ZERO : unitPrice;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount == null ? BigDecimal.ZERO : amount;
    }

    public String getQuantityLabel() {
        return quantity + (quantity == 1 ? " unit" : " units");
    }
}
