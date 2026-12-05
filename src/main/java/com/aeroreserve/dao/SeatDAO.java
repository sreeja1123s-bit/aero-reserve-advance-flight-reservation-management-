package com.aeroreserve.dao;

import com.aeroreserve.config.AppConfig;
import com.aeroreserve.config.Database;
import com.aeroreserve.model.Seat;
import com.aeroreserve.model.SeatClass;
import com.aeroreserve.utils.DataAccessException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Seat map generation and atomic seat inventory operations.
 */
public class SeatDAO {

    private static final String[] BUSINESS_LETTERS = {"A", "C", "D", "F"};
    private static final String[] ECONOMY_LETTERS = {"A", "B", "C", "D", "E", "F"};

    public List<Seat> findByFlight(long flightId) {
        List<Seat> seats = new ArrayList<>();
        String sql = """
                SELECT id, flight_id, seat_number, seat_class, price, is_available
                FROM seats WHERE flight_id = ? ORDER BY id
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, flightId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    seats.add(map(rs));
                }
            }
            return seats;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load seat map", e);
        }
    }

    public Optional<Seat> findById(long seatId) {
        String sql = "SELECT id, flight_id, seat_number, seat_class, price, is_available FROM seats WHERE id = ?";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, seatId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load seat", e);
        }
    }

    /**
     * Creates the complete seat map for a flight. Business seats occupy the front rows (four
     * abreast), economy seats follow (six abreast). Called only for new flights or flights without
     * reservations, so recreating rows is safe.
     */
    public void generateSeatMap(Connection connection, long flightId, int businessSeats,
                                int economySeats, BigDecimal basePrice) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement("DELETE FROM seats WHERE flight_id = ?")) {
            delete.setLong(1, flightId);
            delete.executeUpdate();
        }

        BigDecimal businessPrice = basePrice
                .multiply(AppConfig.businessMultiplier())
                .setScale(2, RoundingMode.HALF_UP);

        String insertSql = """
                INSERT INTO seats (flight_id, seat_number, seat_class, price, is_available)
                VALUES (?, ?, ?, ?, 1)
                """;
        try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
            int created = 0;
            int businessRowCount = (int) Math.ceil(businessSeats / (double) BUSINESS_LETTERS.length);
            int row = 1;
            while (created < businessSeats) {
                for (String letter : BUSINESS_LETTERS) {
                    if (created >= businessSeats) break;
                    addSeatBatch(insert, flightId, row + letter, SeatClass.BUSINESS, businessPrice);
                    created++;
                }
                row++;
            }

            int economyCreated = 0;
            int economyRow = businessRowCount + 1;
            while (economyCreated < economySeats) {
                for (String letter : ECONOMY_LETTERS) {
                    if (economyCreated >= economySeats) break;
                    addSeatBatch(insert, flightId, economyRow + letter, SeatClass.ECONOMY, basePrice);
                    economyCreated++;
                }
                economyRow++;
            }
            insert.executeBatch();
        }

        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE flights SET available_seats = ? WHERE id = ?")) {
            update.setInt(1, businessSeats + economySeats);
            update.setLong(2, flightId);
            update.executeUpdate();
        }
    }

    private void addSeatBatch(PreparedStatement insert, long flightId, String seatNumber,
                              SeatClass seatClass, BigDecimal price) throws SQLException {
        insert.setLong(1, flightId);
        insert.setString(2, seatNumber);
        insert.setString(3, seatClass.name());
        insert.setDouble(4, price.doubleValue());
        insert.addBatch();
    }

    /**
     * Atomically claims a seat. Returns false if another booking got it first.
     */
    public boolean occupy(Connection connection, long seatId, long flightId) throws SQLException {
        String sql = """
                UPDATE seats SET is_available = 0
                WHERE id = ? AND flight_id = ? AND is_available = 1
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, seatId);
            statement.setLong(2, flightId);
            return statement.executeUpdate() == 1;
        }
    }

    /**
     * Releases every seat linked to a booking and recomputes the flight's available-seat counter
     * from the seat table (idempotent and resistant to drift).
     */
    public void releaseByBooking(Connection connection, long bookingId, long flightId) throws SQLException {
        String releaseSql = """
                UPDATE seats SET is_available = 1
                WHERE id IN (SELECT seat_id FROM booking_passengers
                             WHERE booking_id = ? AND seat_id IS NOT NULL)
                """;
        try (PreparedStatement statement = connection.prepareStatement(releaseSql)) {
            statement.setLong(1, bookingId);
            statement.executeUpdate();
        }
        String recomputeSql = """
                UPDATE flights
                SET available_seats = (SELECT COUNT(*) FROM seats
                                       WHERE flight_id = ? AND is_available = 1)
                WHERE id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(recomputeSql)) {
            statement.setLong(1, flightId);
            statement.setLong(2, flightId);
            statement.executeUpdate();
        }
    }

    /**
     * Startup consistency check: seats referenced by active bookings are marked occupied, all
     * other seats available, and each flight counter is recalculated exactly.
     */
    public void reconcileInventory() {
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("""
                    UPDATE seats
                    SET is_available = CASE WHEN EXISTS (
                        SELECT 1
                        FROM booking_passengers bp
                        JOIN bookings b ON b.id = bp.booking_id
                        WHERE bp.seat_id = seats.id
                          AND b.status IN ('PENDING_PAYMENT', 'CONFIRMED')
                    ) THEN 0 ELSE 1 END
                    """)) {
                statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    UPDATE flights
                    SET available_seats = (SELECT COUNT(*) FROM seats
                                           WHERE seats.flight_id = flights.id
                                             AND seats.is_available = 1)
                    """)) {
                statement.executeUpdate();
            }
            connection.commit();
        } catch (SQLException e) {
            throw new DataAccessException("Unable to reconcile seat inventory", e);
        }
    }

    public int countAvailable(long flightId) {
        String sql = "SELECT COUNT(*) FROM seats WHERE flight_id = ? AND is_available = 1";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, flightId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Unable to count available seats", e);
        }
    }

    private Seat map(ResultSet rs) throws SQLException {
        Seat seat = new Seat();
        seat.setId(rs.getLong("id"));
        seat.setFlightId(rs.getLong("flight_id"));
        seat.setSeatNumber(rs.getString("seat_number"));
        seat.setSeatClass(SeatClass.valueOf(rs.getString("seat_class")));
        seat.setPrice(DaoUtils.money(rs, "price"));
        seat.setAvailable(rs.getInt("is_available") == 1);
        return seat;
    }
}
