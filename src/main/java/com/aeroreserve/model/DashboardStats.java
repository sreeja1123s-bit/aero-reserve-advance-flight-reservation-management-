package com.aeroreserve.model;

import java.math.BigDecimal;

/**
 * Aggregated metrics shown on the administrator dashboard.
 */
public record DashboardStats(
        int totalUsers,
        int totalBookings,
        int confirmedBookings,
        int cancelledBookings,
        int todayBookings,
        int totalFlights,
        int upcomingFlights,
        BigDecimal totalRevenue,
        BigDecimal todayRevenue,
        BigDecimal totalRefunds) {
}
