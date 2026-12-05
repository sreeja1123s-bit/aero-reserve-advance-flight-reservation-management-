package com.aeroreserve.service;

import com.aeroreserve.dao.AddOnDAO;
import com.aeroreserve.dao.FlightDAO;
import com.aeroreserve.dao.LocationDAO;
import com.aeroreserve.dao.SeatDAO;
import com.aeroreserve.model.AddOn;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightSearchCriteria;
import com.aeroreserve.model.Location;
import com.aeroreserve.model.Seat;
import com.aeroreserve.utils.ValidationException;
import com.aeroreserve.utils.Validators;

import java.util.List;

/**
 * Flight search and seat-map use-cases.
 */
public class FlightService {

    private final FlightDAO flightDAO;
    private final SeatDAO seatDAO;
    private final LocationDAO locationDAO;
    private final AddOnDAO addOnDAO;

    public FlightService(FlightDAO flightDAO, SeatDAO seatDAO, LocationDAO locationDAO, AddOnDAO addOnDAO) {
        this.flightDAO = flightDAO;
        this.seatDAO = seatDAO;
        this.locationDAO = locationDAO;
        this.addOnDAO = addOnDAO;
    }

    public List<Location> listLocations() {
        return locationDAO.findAll();
    }

    public List<AddOn> listAddOns() {
        return addOnDAO.findActive();
    }

    /**
     * Fetches flights that match route, date and the requested number of passengers.
     */
    public List<Flight> search(FlightSearchCriteria criteria) {
        if (criteria == null) {
            throw new ValidationException("Enter your search criteria.");
        }
        if (criteria.origin() == null || criteria.destination() == null) {
            throw new ValidationException("Select both origin and destination.");
        }
        if (criteria.origin().getId() == criteria.destination().getId()) {
            throw new ValidationException("Origin and destination must be different.");
        }
        Validators.travelDate(criteria.date());
        Validators.passengers(criteria.passengers());
        return flightDAO.search(
                criteria.origin().getAirportCode(),
                criteria.destination().getAirportCode(),
                criteria.date(),
                criteria.passengers());
    }

    public Flight getFlight(long flightId) {
        return flightDAO.findById(flightId)
                .orElseThrow(() -> new ValidationException("That flight is no longer available."));
    }

    public List<Seat> seatMap(long flightId) {
        return seatDAO.findByFlight(flightId);
    }

    public List<Flight> upcomingFlights(int limit) {
        return flightDAO.findUpcoming(limit);
    }

    public FlightDAO getFlightDAO() {
        return flightDAO;
    }
}
