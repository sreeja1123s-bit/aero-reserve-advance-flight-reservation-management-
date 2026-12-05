package com.aeroreserve.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Aggregate root for a reservation. A booking may be pending while the simulated payment is being
 * completed, then confirmed with a PNR once payment succeeds.
 */
public class Booking {

    private long id;
    private String pnr;
    private long userId;
    private long flightId;
    private BookingStatus status = BookingStatus.PENDING_PAYMENT;
    private BigDecimal baseFare = BigDecimal.ZERO;
    private BigDecimal taxes = BigDecimal.ZERO;
    private BigDecimal addOnTotal = BigDecimal.ZERO;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private int passengerCount;
    private String contactEmail;
    private String contactPhone;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private String customerName;
    private String customerEmail;
    private Flight flight;
    private List<Passenger> passengers = new ArrayList<>();
    private List<BookingAddOn> addOns = new ArrayList<>();
    private Payment payment;
    private Cancellation cancellation;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getPnr() {
        return pnr;
    }

    public void setPnr(String pnr) {
        this.pnr = pnr;
    }

    public String getPnrDisplay() {
        return pnr == null || pnr.isBlank() ? "PENDING" : pnr;
    }

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public long getFlightId() {
        return flightId;
    }

    public void setFlightId(long flightId) {
        this.flightId = flightId;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status == null ? BookingStatus.PENDING_PAYMENT : status;
    }

    public BigDecimal getBaseFare() {
        return baseFare;
    }

    public void setBaseFare(BigDecimal baseFare) {
        this.baseFare = baseFare == null ? BigDecimal.ZERO : baseFare;
    }

    public BigDecimal getTaxes() {
        return taxes;
    }

    public void setTaxes(BigDecimal taxes) {
        this.taxes = taxes == null ? BigDecimal.ZERO : taxes;
    }

    public BigDecimal getAddOnTotal() {
        return addOnTotal;
    }

    public void setAddOnTotal(BigDecimal addOnTotal) {
        this.addOnTotal = addOnTotal == null ? BigDecimal.ZERO : addOnTotal;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount == null ? BigDecimal.ZERO : totalAmount;
    }

    public int getPassengerCount() {
        return passengerCount;
    }

    public void setPassengerCount(int passengerCount) {
        this.passengerCount = passengerCount;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public Flight getFlight() {
        return flight;
    }

    public void setFlight(Flight flight) {
        this.flight = flight;
    }

    public List<Passenger> getPassengers() {
        return passengers;
    }

    public void setPassengers(List<Passenger> passengers) {
        this.passengers = passengers == null ? new ArrayList<>() : passengers;
    }

    public List<BookingAddOn> getAddOns() {
        return addOns;
    }

    public void setAddOns(List<BookingAddOn> addOns) {
        this.addOns = addOns == null ? new ArrayList<>() : addOns;
    }

    public Payment getPayment() {
        return payment;
    }

    public void setPayment(Payment payment) {
        this.payment = payment;
    }

    public Cancellation getCancellation() {
        return cancellation;
    }

    public void setCancellation(Cancellation cancellation) {
        this.cancellation = cancellation;
    }

    public boolean isConfirmed() {
        return status == BookingStatus.CONFIRMED;
    }

    public boolean isPending() {
        return status == BookingStatus.PENDING_PAYMENT;
    }

    public boolean isCancelled() {
        return status == BookingStatus.CANCELLED || status == BookingStatus.EXPIRED;
    }

    public String getRoute() {
        return flight == null ? "-" : flight.getRoute();
    }

    public String getFlightNumber() {
        return flight == null ? "-" : flight.getFlightNumber();
    }

    public LocalDateTime getDepartureTime() {
        return flight == null ? null : flight.getDepartureTime();
    }

    public String getSeatNumbers() {
        if (passengers.isEmpty()) return "-";
        return passengers.stream()
                .filter(Passenger::isSeated)
                .map(Passenger::getSeatNumber)
                .sorted()
                .collect(Collectors.joining(", "));
    }

    public String getPassengerNames() {
        if (passengers.isEmpty()) return "-";
        return passengers.stream().map(Passenger::getFullName).collect(Collectors.joining(", "));
    }

    public String getStatusLabel() {
        return status == null ? "-" : status.getLabel();
    }

    public BigDecimal getRefundAmount() {
        return cancellation == null ? BigDecimal.ZERO : cancellation.getRefundAmount();
    }
}
