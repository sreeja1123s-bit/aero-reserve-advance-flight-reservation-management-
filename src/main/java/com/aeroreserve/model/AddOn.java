package com.aeroreserve.model;

import java.math.BigDecimal;

/**
 * Optional ancillary product (baggage, meal, insurance, ...).
 */
public class AddOn {

    private long id;
    private String code;
    private String name;
    private String description;
    private BigDecimal price = BigDecimal.ZERO;
    private boolean perPassenger = true;
    private boolean active = true;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price == null ? BigDecimal.ZERO : price;
    }

    public boolean isPerPassenger() {
        return perPassenger;
    }

    public void setPerPassenger(boolean perPassenger) {
        this.perPassenger = perPassenger;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public int quantityFor(int passengerCount) {
        return perPassenger ? Math.max(passengerCount, 1) : 1;
    }

    public BigDecimal amountFor(int passengerCount) {
        return price.multiply(BigDecimal.valueOf(quantityFor(passengerCount)));
    }

    public String getPriceLabel() {
        return com.aeroreserve.utils.Formats.money(price) + (perPassenger ? " / passenger" : " / booking");
    }
}
