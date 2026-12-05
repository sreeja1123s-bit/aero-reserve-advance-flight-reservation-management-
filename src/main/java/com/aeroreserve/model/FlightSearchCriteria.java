package com.aeroreserve.model;

import java.time.LocalDate;

/**
 * Search parameters entered on the flight search screen.
 */
public record FlightSearchCriteria(Location origin, Location destination, LocalDate date, int passengers) {

    public FlightSearchCriteria withDate(LocalDate newDate) {
        return new FlightSearchCriteria(origin, destination, newDate, passengers);
    }

    public String routeLabel() {
        return origin.getCity() + " \u2192 " + destination.getCity();
    }

    public String dateLabel() {
        return com.aeroreserve.utils.Formats.date(date);
    }
}
