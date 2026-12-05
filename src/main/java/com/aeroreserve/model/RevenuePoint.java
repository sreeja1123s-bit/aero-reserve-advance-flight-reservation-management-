package com.aeroreserve.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One bar in the seven-day revenue chart.
 */
public record RevenuePoint(LocalDate date, BigDecimal amount) {
}
