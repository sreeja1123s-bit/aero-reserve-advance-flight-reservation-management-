package com.aeroreserve.model;

import java.math.BigDecimal;

/**
 * A passenger travelling under a booking. Each passenger owns exactly one seat.
 */
public class Passenger extends Person {

    private long id;
    private long bookingId;
    private int age;
    private Gender gender = Gender.MALE;
    private String passportNumber;
    private Long seatId;
    private String seatNumber;
    private SeatClass seatClass;
    private BigDecimal ticketPrice = BigDecimal.ZERO;

    public Passenger() {
    }

    public Passenger(String fullName, int age, Gender gender, String email, String phone) {
        super(fullName, email, phone);
        this.age = age;
        this.gender = gender;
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

    public int getAge() {
        return age;
    }

    public void setAge(int age) {
        this.age = age;
    }

    public Gender getGender() {
        return gender;
    }

    public void setGender(Gender gender) {
        this.gender = gender == null ? Gender.OTHER : gender;
    }

    public String getPassportNumber() {
        return passportNumber;
    }

    public void setPassportNumber(String passportNumber) {
        this.passportNumber = passportNumber;
    }

    public Long getSeatId() {
        return seatId;
    }

    public void setSeatId(Long seatId) {
        this.seatId = seatId;
    }

    public String getSeatNumber() {
        return seatNumber;
    }

    public void setSeatNumber(String seatNumber) {
        this.seatNumber = seatNumber;
    }

    public SeatClass getSeatClass() {
        return seatClass;
    }

    public void setSeatClass(SeatClass seatClass) {
        this.seatClass = seatClass;
    }

    public BigDecimal getTicketPrice() {
        return ticketPrice;
    }

    public void setTicketPrice(BigDecimal ticketPrice) {
        this.ticketPrice = ticketPrice == null ? BigDecimal.ZERO : ticketPrice;
    }

    public boolean isSeated() {
        return seatId != null && seatNumber != null;
    }

    @Override
    public String getDisplayName() {
        return getFullName();
    }
}
