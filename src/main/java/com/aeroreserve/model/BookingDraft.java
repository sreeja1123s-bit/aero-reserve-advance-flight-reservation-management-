package com.aeroreserve.model;

import com.aeroreserve.config.AppConfig;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mutable in-progress reservation held by the booking wizard. It performs preview calculations
 * only; authoritative prices are recalculated from the database when the booking is persisted.
 */
public class BookingDraft {

    private final Flight flight;
    private int passengerCount;
    private final List<Passenger> passengers = new ArrayList<>();
    private final Map<Long, Seat> selectedSeats = new LinkedHashMap<>();
    private final Map<Long, AddOn> selectedAddOns = new LinkedHashMap<>();
    private String contactEmail;
    private String contactPhone;

    public BookingDraft(Flight flight, int passengerCount) {
        this.flight = flight;
        setPassengerCount(passengerCount);
    }

    public Flight getFlight() {
        return flight;
    }

    public int getPassengerCount() {
        return passengerCount;
    }

    public final void setPassengerCount(int passengerCount) {
        this.passengerCount = passengerCount;
        while (passengers.size() < passengerCount) {
            passengers.add(new Passenger());
        }
        while (passengers.size() > passengerCount) {
            passengers.remove(passengers.size() - 1);
        }
    }

    public List<Passenger> getPassengers() {
        return passengers;
    }

    public Passenger getPassenger(int index) {
        return passengers.get(index);
    }

    public Collection<Seat> getSelectedSeats() {
        return selectedSeats.values();
    }

    public List<Seat> getSelectedSeatList() {
        return new ArrayList<>(selectedSeats.values());
    }

    public boolean isSeatSelected(long seatId) {
        return selectedSeats.containsKey(seatId);
    }

    public boolean addSeat(Seat seat) {
        if (selectedSeats.size() >= passengerCount) {
            return false;
        }
        selectedSeats.put(seat.getId(), seat);
        return true;
    }

    public void removeSeat(long seatId) {
        selectedSeats.remove(seatId);
    }

    public void clearSeats() {
        selectedSeats.clear();
    }

    public Collection<AddOn> getSelectedAddOns() {
        return selectedAddOns.values();
    }

    public boolean isAddOnSelected(long addOnId) {
        return selectedAddOns.containsKey(addOnId);
    }

    public void setAddOn(AddOn addOn, boolean selected) {
        if (selected) {
            selectedAddOns.put(addOn.getId(), addOn);
        } else {
            selectedAddOns.remove(addOn.getId());
        }
    }

    public int quantityFor(AddOn addOn) {
        return addOn.isPerPassenger() ? passengerCount : 1;
    }

    public BigDecimal getBaseFare() {
        return selectedSeats.values().stream()
                .map(Seat::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getAirportFees() {
        return AppConfig.airportFee()
                .multiply(BigDecimal.valueOf(passengerCount))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getTaxes() {
        BigDecimal tax = getBaseFare()
                .multiply(BigDecimal.valueOf(AppConfig.taxRate()))
                .setScale(2, RoundingMode.HALF_UP);
        return tax.add(getAirportFees()).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getAddOnTotal() {
        return selectedAddOns.values().stream()
                .map(addOn -> addOn.getPrice().multiply(BigDecimal.valueOf(quantityFor(addOn))))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getTotalAmount() {
        return getBaseFare().add(getTaxes()).add(getAddOnTotal()).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getTaxRate() {
        return BigDecimal.valueOf(AppConfig.taxRate());
    }

    public BigDecimal getAirportFeePerPassenger() {
        return AppConfig.airportFee();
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

    /**
     * Assigns the selected seats to passengers in selection order for display/ticketing.
     */
    public void assignSeatsToPassengers() {
        List<Seat> seats = getSelectedSeatList();
        for (int i = 0; i < passengers.size() && i < seats.size(); i++) {
            Seat seat = seats.get(i);
            Passenger passenger = passengers.get(i);
            passenger.setSeatId(seat.getId());
            passenger.setSeatNumber(seat.getSeatNumber());
            passenger.setSeatClass(seat.getSeatClass());
            passenger.setTicketPrice(seat.getPrice());
        }
    }
}
