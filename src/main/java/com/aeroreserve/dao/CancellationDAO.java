package com.aeroreserve.dao;

import com.aeroreserve.config.Database;
import com.aeroreserve.model.Cancellation;
import com.aeroreserve.model.CancellationRecord;
import com.aeroreserve.model.CancellationStatus;
import com.aeroreserve.utils.DataAccessException;
import com.aeroreserve.utils.DateTimeUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Cancellation records and administrator audit queries.
 */
public class CancellationDAO {

    public long insert(Connection connection, Cancellation cancellation) throws SQLException {
        String sql = """
                INSERT INTO cancellations (booking_id, status, refund_amount, cancellation_fee,
                                           reason, requested_at, processed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, cancellation.getBookingId());
            statement.setString(2, cancellation.getStatus().name());
            statement.setDouble(3, cancellation.getRefundAmount().doubleValue());
            statement.setDouble(4, cancellation.getCancellationFee().doubleValue());
            statement.setString(5, cancellation.getReason());
            statement.setString(6, DateTimeUtils.toDb(cancellation.getRequestedAt() == null
                    ? DateTimeUtils.now() : cancellation.getRequestedAt()));
            statement.setString(7, cancellation.getProcessedAt() == null ? null
                    : DateTimeUtils.toDb(cancellation.getProcessedAt()));
            statement.executeUpdate();
            long id = DaoUtils.insertAndReturnId(statement);
            cancellation.setId(id);
            return id;
        }
    }

    public Optional<Cancellation> findByBookingId(long bookingId) {
        String sql = """
                SELECT id, booking_id, status, refund_amount, cancellation_fee, reason,
                       requested_at, processed_at
                FROM cancellations WHERE booking_id = ?
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, bookingId);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Cancellation cancellation = new Cancellation();
                cancellation.setId(rs.getLong("id"));
                cancellation.setBookingId(rs.getLong("booking_id"));
                cancellation.setStatus(CancellationStatus.valueOf(rs.getString("status")));
                cancellation.setRefundAmount(DaoUtils.money(rs, "refund_amount"));
                cancellation.setCancellationFee(DaoUtils.money(rs, "cancellation_fee"));
                cancellation.setReason(rs.getString("reason"));
                cancellation.setRequestedAt(DateTimeUtils.fromDb(rs.getString("requested_at")));
                cancellation.setProcessedAt(DateTimeUtils.fromDb(rs.getString("processed_at")));
                return Optional.of(cancellation);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load cancellation", e);
        }
    }

    public List<CancellationRecord> findAllRecords() {
        List<CancellationRecord> records = new ArrayList<>();
        String sql = """
                SELECT c.id, b.pnr, f.flight_number,
                       o.city || ' → ' || d.city AS route, f.departure_time,
                       u.full_name AS customer_name, c.refund_amount, c.cancellation_fee,
                       c.reason, c.status, c.requested_at, c.processed_at
                FROM cancellations c
                JOIN bookings b ON b.id = c.booking_id
                JOIN users u ON u.id = b.user_id
                JOIN flights f ON f.id = b.flight_id
                JOIN locations o ON o.id = f.origin_id
                JOIN locations d ON d.id = f.destination_id
                ORDER BY c.requested_at DESC
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                records.add(new CancellationRecord(
                        rs.getLong("id"),
                        rs.getString("pnr"),
                        rs.getString("flight_number"),
                        rs.getString("route"),
                        DateTimeUtils.fromDb(rs.getString("departure_time")),
                        rs.getString("customer_name"),
                        DaoUtils.money(rs, "refund_amount"),
                        DaoUtils.money(rs, "cancellation_fee"),
                        rs.getString("reason"),
                        CancellationStatus.valueOf(rs.getString("status")),
                        DateTimeUtils.fromDb(rs.getString("requested_at")),
                        DateTimeUtils.fromDb(rs.getString("processed_at"))
                ));
            }
            return records;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load cancellation records", e);
        }
    }
}
