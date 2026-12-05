package com.aeroreserve.model;

import java.math.BigDecimal;

/**
 * Revenue grouped by route/ flight for the reports table.
 */
public record RouteRevenue(String route, String flightNumber, int bookings, int passengers, BigDecimal revenue) {
}
