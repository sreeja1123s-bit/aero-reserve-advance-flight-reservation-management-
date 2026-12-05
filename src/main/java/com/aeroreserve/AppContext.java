package com.aeroreserve;

import com.aeroreserve.controller.AdminController;
import com.aeroreserve.controller.AuthController;
import com.aeroreserve.controller.BookingController;
import com.aeroreserve.controller.FlightSearchController;
import com.aeroreserve.dao.AddOnDAO;
import com.aeroreserve.dao.BookingDAO;
import com.aeroreserve.dao.CancellationDAO;
import com.aeroreserve.dao.FlightDAO;
import com.aeroreserve.dao.LocationDAO;
import com.aeroreserve.dao.PaymentDAO;
import com.aeroreserve.dao.ReportDAO;
import com.aeroreserve.dao.SeatDAO;
import com.aeroreserve.dao.UserDAO;
import com.aeroreserve.model.User;
import com.aeroreserve.service.AdminService;
import com.aeroreserve.service.AuthService;
import com.aeroreserve.service.BookingService;
import com.aeroreserve.service.DemoDataService;
import com.aeroreserve.service.FlightService;
import com.aeroreserve.service.NotificationService;
import com.aeroreserve.service.PaymentService;
import com.aeroreserve.service.TicketService;
import com.aeroreserve.utils.AuthException;

/**
 * Application composition root and in-memory session. Constructs the DAO, service and controller
 * layers once and shares them with the screens.
 */
public final class AppContext {

    private final UserDAO userDAO = new UserDAO();
    private final LocationDAO locationDAO = new LocationDAO();
    private final FlightDAO flightDAO = new FlightDAO();
    private final SeatDAO seatDAO = new SeatDAO();
    private final AddOnDAO addOnDAO = new AddOnDAO();
    private final BookingDAO bookingDAO = new BookingDAO();
    private final PaymentDAO paymentDAO = new PaymentDAO();
    private final CancellationDAO cancellationDAO = new CancellationDAO();
    private final ReportDAO reportDAO = new ReportDAO();

    private final AuthService authService = new AuthService(userDAO);
    private final FlightService flightService =
            new FlightService(flightDAO, seatDAO, locationDAO, addOnDAO);
    private final BookingService bookingService = new BookingService(
            bookingDAO, flightDAO, seatDAO, addOnDAO, cancellationDAO);
    private final PaymentService paymentService =
            new PaymentService(bookingDAO, paymentDAO, seatDAO);
    private final AdminService adminService = new AdminService(
            flightDAO, seatDAO, locationDAO, addOnDAO, bookingDAO,
            cancellationDAO, reportDAO, userDAO);
    private final TicketService ticketService = new TicketService();
    private final NotificationService notificationService = new NotificationService();
    private final DemoDataService demoDataService = new DemoDataService(
            authService, flightDAO, seatDAO, locationDAO, addOnDAO, reportDAO, userDAO);

    private final AuthController authController = new AuthController(authService);
    private final FlightSearchController flightSearchController =
            new FlightSearchController(flightService);
    private final BookingController bookingController = new BookingController(
            bookingService, paymentService, ticketService, notificationService);
    private final AdminController adminController = new AdminController(
            adminService, bookingService, ticketService, notificationService);

    private User currentUser;

    public User getCurrentUser() {
        return currentUser;
    }

    public User requireUser() {
        if (currentUser == null) {
            throw new AuthException("Please sign in to continue.");
        }
        return currentUser;
    }

    public void setCurrentUser(User currentUser) {
        this.currentUser = currentUser;
    }

    public void logout() {
        this.currentUser = null;
    }

    public boolean isAdmin() {
        return currentUser != null && currentUser.isAdmin();
    }

    public UserDAO getUserDAO() {
        return userDAO;
    }

    public LocationDAO getLocationDAO() {
        return locationDAO;
    }

    public FlightDAO getFlightDAO() {
        return flightDAO;
    }

    public SeatDAO getSeatDAO() {
        return seatDAO;
    }

    public AddOnDAO getAddOnDAO() {
        return addOnDAO;
    }

    public BookingDAO getBookingDAO() {
        return bookingDAO;
    }

    public PaymentDAO getPaymentDAO() {
        return paymentDAO;
    }

    public CancellationDAO getCancellationDAO() {
        return cancellationDAO;
    }

    public ReportDAO getReportDAO() {
        return reportDAO;
    }

    public AuthService getAuthService() {
        return authService;
    }

    public FlightService getFlightService() {
        return flightService;
    }

    public BookingService getBookingService() {
        return bookingService;
    }

    public PaymentService getPaymentService() {
        return paymentService;
    }

    public AdminService getAdminService() {
        return adminService;
    }

    public TicketService getTicketService() {
        return ticketService;
    }

    public NotificationService getNotificationService() {
        return notificationService;
    }

    public DemoDataService getDemoDataService() {
        return demoDataService;
    }

    public AuthController getAuthController() {
        return authController;
    }

    public FlightSearchController getFlightSearchController() {
        return flightSearchController;
    }

    public BookingController getBookingController() {
        return bookingController;
    }

    public AdminController getAdminController() {
        return adminController;
    }
}
