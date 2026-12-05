package com.aeroreserve.dao;

import com.aeroreserve.config.Database;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.DashboardStats;
import com.aeroreserve.model.Gender;
import com.aeroreserve.model.PassengerRecord;
import com.aeroreserve.model.RevenuePoint;
import com.aeroreserve.model.RouteRevenue;
import com.aeroreserve.model.SeatClass;
import com.aeroreserve.utils.DataAccessException;
import com.aeroreserve.utils.DateTimeUtils;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Read-only aggregate queries used by dashboards and reports.
 */
public class ReportDAO {

    public DashboardStats dashboardStats() {
        String sql = """
                SELECT
                    (SELECT COUNT(*) FROM users) AS total_users,
                    (SELECT COUNT(*) FROM bookings) AS total_bookings,
                    (SELECT COUNT(*) FROM bookings WHERE status = 'CONFIRMED') AS confirmed_bookings,
                    (SELECT COUNT(*) FROM bookings WHERE status = 'CANCELLED') AS cancelled_bookings,
                    (SELECT COUNT(*) FROM bookings WHERE date(created_at) = date('now', 'localtime')) AS today_bookings,
                    (SELECT COUNT(*) FROM flights) AS total_flights,
                    (SELECT COUNT(*) FROM flights
                     WHERE status = 'SCHEDULED'
                       AND departure_time > datetime('now', 'localtime')) AS upcoming_flights,
                    (SELECT COALESCE(SUM(total_amount), 0) FROM bookings
                     WHERE status = 'CONFIRMED') AS revenue,
                    (SELECT COALESCE(SUM(total_amount), 0) FROM bookings
                     WHERE status = 'CONFIRMED'
                       AND date(created_at) = date('now', 'localtime')) AS today_revenue,
                    (SELECT COALESCE(SUM(refund_amount), 0) FROM cancellations) AS refunds
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            if (!rs.next()) {
                return new DashboardStats(0, 0, 0, 0, 0, 0, 0,
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
            }
            return new DashboardStats(
                    rs.getInt("total_users"),
                    rs.getInt("total_bookings"),
                    rs.getInt("confirmed_bookings"),
                    rs.getInt("cancelled_bookings"),
                    rs.getInt("today_bookings"),
                    rs.getInt("total_flights"),
                    rs.getInt("upcoming_flights"),
                    DaoUtils.money(rs, "revenue"),
                    DaoUtils.money(rs, "today_revenue"),
                    DaoUtils.money(rs, "refunds")
            );
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load dashboard metrics", e);
        }
    }

    public List<RevenuePoint> revenueLastDays(int days) {
        List<RevenuePoint> points = new ArrayList<>();
        String sql = """
                SELECT COALESCE(SUM(total_amount), 0) AS amount
                FROM bookings
                WHERE status = 'CONFIRMED' AND date(created_at) = ?
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            LocalDate today = LocalDate.now();
            for (int offset = days - 1; offset >= 0; offset--) {
                LocalDate date = today.minusDays(offset);
                statement.setString(1, date.toString());
                try (ResultSet rs = statement.executeQuery()) {
                    BigDecimal amount = rs.next() ? DaoUtils.money(rs, "amount") : BigDecimal.ZERO;
                    points.add(new RevenuePoint(date, amount));
                }
            }
            return points;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load revenue chart", e);
        }
    }

    public List<RouteRevenue> routeRevenue() {
        List<RouteRevenue> rows = new ArrayList<>();
        String sql = """
                SELECT o.city || ' → ' || d.city AS route, f.flight_number,
                       COUNT(b.id) AS bookings,
                       COALESCE(SUM(b.passenger_count), 0) AS passengers,
                       COALESCE(SUM(b.total_amount), 0) AS revenue
                FROM bookings b
                JOIN flights f ON f.id = b.flight_id
                JOIN locations o ON o.id = f.origin_id
                JOIN locations d ON d.id = f.destination_id
                WHERE b.status = 'CONFIRMED'
                GROUP BY f.id
                ORDER BY revenue DESC
                LIMIT 100
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                rows.add(new RouteRevenue(
                        rs.getString("route"),
                        rs.getString("flight_number"),
                        rs.getInt("bookings"),
                        rs.getInt("passengers"),
                        DaoUtils.money(rs, "revenue")
                ));
            }
            return rows;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load route revenue", e);
        }
    }

    public List<PassengerRecord> passengerRecords() {
        List<PassengerRecord> records = new ArrayList<>();
        String sql = """
                SELECT bp.id AS passenger_id, b.pnr, bp.full_name, bp.age, bp.gender,
                       bp.email, bp.phone, f.flight_number,
                       o.city || ' → ' || d.city AS route, f.departure_time,
                       bp.seat_number, bp.seat_class, bp.ticket_price, b.status AS booking_status
                FROM booking_passengers bp
                JOIN bookings b ON b.id = bp.booking_id
                JOIN flights f ON f.id = b.flight_id
                JOIN locations o ON o.id = f.origin_id
                JOIN locations d ON d.id = f.destination_id
                ORDER BY b.created_at DESC, bp.id
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                String seatClass = rs.getString("seat_class");
                records.add(new PassengerRecord(
                        rs.getLong("passenger_id"),
                        rs.getString("pnr"),
                        rs.getString("full_name"),
                        rs.getInt("age"),
                        Gender.valueOf(rs.getString("gender")),
                        rs.getString("email"),
                        rs.getString("phone"),
                        rs.getString("flight_number"),
                        rs.getString("route"),
                        DateTimeUtils.fromDb(rs.getString("departure_time")),
                        rs.getString("seat_number"),
                        seatClass == null ? null : SeatClass.valueOf(seatClass),
                        DaoUtils.money(rs, "ticket_price"),
                        BookingStatus.valueOf(rs.getString("booking_status"))
                ));
            }
            return records;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load passenger register", e);
        }
    }
}
