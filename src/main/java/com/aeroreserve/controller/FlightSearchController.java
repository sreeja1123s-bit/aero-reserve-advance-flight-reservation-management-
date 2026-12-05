package com.aeroreserve.controller;

import com.aeroreserve.model.AddOn;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightSearchCriteria;
import com.aeroreserve.model.Location;
import com.aeroreserve.model.Seat;
import com.aeroreserve.service.FlightService;

import java.util.List;

/**
 * Thin controller between flight search screens and the flight service.
 */
public class FlightSearchController {

    private final FlightService flightService;

    public FlightSearchController(FlightService flightService) {
        this.flightService = flightService;
    }

    public List<Location> locations() {
        return flightService.listLocations();
    }

    public List<Flight> search(FlightSearchCriteria criteria) {
        return flightService.search(criteria);
    }

    public Flight getFlight(long id) {
        return flightService.getFlight(id);
    }

    public List<Seat> seatMap(long flightId) {
        return flightService.seatMap(flightId);
    }

    public List<AddOn> addOns() {
        return flightService.listAddOns();
    }
}
