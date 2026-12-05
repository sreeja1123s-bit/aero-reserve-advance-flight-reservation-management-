package com.aeroreserve.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A dated flight departure. Seat inventory and fare are attached to the specific departure,
 * which keeps availability accurate per travel date.
 */
public class Flight {

    private long id;
    private String flightNumber;
    private String airline;
    private Location origin;
    private Location destination;
    private LocalDateTime departureTime;
    private LocalDateTime arrivalTime;
    private int durationMinutes;
    private BigDecimal basePrice = BigDecimal.ZERO;
    private int businessSeats;
    private int economySeats;
    private int availableSeats;
    private FlightStatus status = FlightStatus.SCHEDULED;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getFlightNumber() {
        return flightNumber;
    }

    public void setFlightNumber(String flightNumber) {
        this.flightNumber = flightNumber;
    }

    public String getAirline() {
        return airline;
    }

    public void setAirline(String airline) {
        this.airline = airline;
    }

    public Location getOrigin() {
        return origin;
    }

    public void setOrigin(Location origin) {
        this.origin = origin;
    }

    public Location getDestination() {
        return destination;
    }

    public void setDestination(Location destination) {
        this.destination = destination;
    }

    public LocalDateTime getDepartureTime() {
        return departureTime;
    }

    public void setDepartureTime(LocalDateTime departureTime) {
        this.departureTime = departureTime;
    }

    public LocalDateTime getArrivalTime() {
        return arrivalTime;
    }

    public void setArrivalTime(LocalDateTime arrivalTime) {
        this.arrivalTime = arrivalTime;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }

    public void setBasePrice(BigDecimal basePrice) {
        this.basePrice = basePrice == null ? BigDecimal.ZERO : basePrice;
    }

    public int getBusinessSeats() {
        return businessSeats;
    }

    public void setBusinessSeats(int businessSeats) {
        this.businessSeats = businessSeats;
    }

    public int getEconomySeats() {
        return economySeats;
    }

    public void setEconomySeats(int economySeats) {
        this.economySeats = economySeats;
    }

    public int getAvailableSeats() {
        return availableSeats;
    }

    public void setAvailableSeats(int availableSeats) {
        this.availableSeats = availableSeats;
    }

    public FlightStatus getStatus() {
        return status;
    }

    public void setStatus(FlightStatus status) {
        this.status = status == null ? FlightStatus.SCHEDULED : status;
    }

    public String getOriginCode() {
        return origin == null ? "---" : origin.getAirportCode();
    }

    public String getDestinationCode() {
        return destination == null ? "---" : destination.getAirportCode();
    }

    public String getOriginCity() {
        return origin == null ? "-" : origin.getCity();
    }

    public String getDestinationCity() {
        return destination == null ? "-" : destination.getCity();
    }

    public String getRoute() {
        return getOriginCity() + " \u2192 " + getDestinationCity();
    }

    public String getRouteCodes() {
        return getOriginCode() + " \u2192 " + getDestinationCode();
    }

    public LocalDate getDepartureDate() {
        return departureTime == null ? null : departureTime.toLocalDate();
    }

    public int getTotalSeats() {
        return businessSeats + economySeats;
    }

    public boolean isBookable() {
        return status == FlightStatus.SCHEDULED
                && departureTime != null
                && departureTime.isAfter(LocalDateTime.now())
                && availableSeats > 0;
    }

    public boolean isLowAvailability() {
        return availableSeats > 0 && availableSeats <= 15;
    }

    public boolean arrivesNextDay() {
        if (departureTime == null || arrivalTime == null) return false;
        return arrivalTime.toLocalDate().isAfter(departureTime.toLocalDate());
    }
}
