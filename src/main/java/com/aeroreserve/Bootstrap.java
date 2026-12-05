package com.aeroreserve;

import com.aeroreserve.config.AppConfig;
import com.aeroreserve.config.Database;
import com.aeroreserve.config.SchemaInitializer;
import com.aeroreserve.service.BookingService;
import com.aeroreserve.service.DemoDataService;

/**
 * Bootstraps the database, schema, reference/demo data and the application context.
 */
public final class Bootstrap {

    private Bootstrap() {
    }

    public static AppContext initialize() {
        AppConfig.ensureRuntimeDirectories();
        try {
            Database.initialize(AppConfig.databasePath());
        } catch (Exception e) {
            throw new IllegalStateException("Unable to open the AeroReserve database: " + e.getMessage(), e);
        }
        SchemaInitializer.initialize();

        AppContext context = new AppContext();
        DemoDataService demo = context.getDemoDataService();
        demo.seedUsers();
        demo.ensureRollingSchedule();

        BookingService bookingService = context.getBookingService();
        int expired = bookingService.expirePendingBookings();
        if (expired > 0) {
            System.out.println("Released " + expired + " expired seat hold(s).");
        }
        bookingService.reconcileInventory();

        demo.seedSampleBooking(bookingService, context.getPaymentService());
        System.out.println("AeroReserve ready. Database: " + Database.databaseFile());
        return context;
    }
}
