package com.aeroreserve.model;

import java.util.Objects;

/**
 * Airport/city served by AeroReserve.
 */
public class Location implements Comparable<Location> {

    private long id;
    private String city;
    private String airportCode;
    private String country;

    public Location() {
    }

    public Location(String city, String airportCode, String country) {
        this.city = city;
        this.airportCode = airportCode;
        this.country = country;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getAirportCode() {
        return airportCode;
    }

    public void setAirportCode(String airportCode) {
        this.airportCode = airportCode;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getDisplayName() {
        return city + " (" + airportCode + ")";
    }

    @Override
    public String toString() {
        return getDisplayName();
    }

    @Override
    public int compareTo(Location other) {
        return this.city.compareToIgnoreCase(other.city);
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) return true;
        if (!(object instanceof Location other)) return false;
        if (id > 0 && other.id > 0) return id == other.id;
        return Objects.equals(airportCode, other.airportCode);
    }

    @Override
    public int hashCode() {
        return id > 0 ? Long.hashCode(id) : Objects.hashCode(airportCode);
    }
}
