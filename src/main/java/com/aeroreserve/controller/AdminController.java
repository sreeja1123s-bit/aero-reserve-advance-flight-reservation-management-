package com.aeroreserve.controller;

import com.aeroreserve.model.AddOn;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.CancellationRecord;
import com.aeroreserve.model.DashboardStats;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightForm;
import com.aeroreserve.model.Location;
import com.aeroreserve.model.PassengerRecord;
import com.aeroreserve.model.RevenuePoint;
import com.aeroreserve.model.RouteRevenue;
import com.aeroreserve.model.User;
import com.aeroreserve.service.AdminService;
import com.aeroreserve.service.BookingService;
import com.aeroreserve.service.NotificationService;
import com.aeroreserve.service.TicketService;
import com.aeroreserve.utils.AppException;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

/**
 * Administrator orchestration for management screens and reports.
 */
public class AdminController {

    private final AdminService adminService;
    private final BookingService bookingService;
    private final TicketService ticketService;
    private final NotificationService notificationService;

    public AdminController(AdminService adminService, BookingService bookingService,
                           TicketService ticketService, NotificationService notificationService) {
        this.adminService = adminService;
        this.bookingService = bookingService;
        this.ticketService = ticketService;
        this.notificationService = notificationService;
    }

    public DashboardStats stats() {
        return adminService.dashboardStats();
    }

    public List<RevenuePoint> revenue(int days) {
        return adminService.revenueLastDays(days);
    }

    public List<RouteRevenue> routeRevenue() {
        return adminService.routeRevenue();
    }

    public List<Flight> flights() {
        return adminService.listFlights();
    }

    public Flight createFlight(FlightForm form) {
        return adminService.createFlight(form);
    }

    public Flight updateFlight(FlightForm form) {
        return adminService.updateFlight(form);
    }

    public void deleteFlight(long id) {
        adminService.deleteFlight(id);
    }

    public List<Location> locations() {
        return adminService.listLocations();
    }

    public Location createLocation(String city, String code, String country) {
        return adminService.createLocation(city, code, country);
    }

    public Location updateLocation(Location location) {
        return adminService.updateLocation(location);
    }

    public void deleteLocation(long id) {
        adminService.deleteLocation(id);
    }

    public List<AddOn> addOns() {
        return adminService.listAddOns();
    }

    public AddOn createAddOn(String code, String name, String description, BigDecimal price,
                             boolean perPassenger, boolean active) {
        return adminService.createAddOn(code, name, description, price, perPassenger, active);
    }

    public AddOn updateAddOn(AddOn addOn) {
        return adminService.updateAddOn(addOn);
    }

    public List<Booking> bookings(String query, BookingStatus status) {
        return adminService.listBookings(query, status);
    }

    public List<User> users() {
        return adminService.listUsers();
    }

    public List<PassengerRecord> passengers() {
        return adminService.passengerRecords();
    }

    public List<CancellationRecord> cancellations() {
        return adminService.cancellationRecords();
    }

    public Booking cancelBooking(long id, User admin, String reason) {
        return bookingService.cancelBooking(id, admin, reason, true);
    }

    public Path ticket(Booking booking) {
        return ticketService.generateTicket(booking);
    }

    public boolean openTicket(Path path) {
        return ticketService.openTicket(path);
    }

    public Path sendCancellationNotice(Booking booking) {
        try {
            return notificationService.sendCancellationNotice(booking);
        } catch (AppException e) {
            return null;
        }
    }

    public Path exportBookingsCsv(Path path) {
        return adminService.exportBookingsCsv(path);
    }
}
