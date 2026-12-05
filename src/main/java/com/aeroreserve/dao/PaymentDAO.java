package com.aeroreserve.dao;

import com.aeroreserve.config.Database;
import com.aeroreserve.model.Payment;
import com.aeroreserve.model.PaymentMethod;
import com.aeroreserve.model.PaymentStatus;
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
 * Audit trail of simulated payment attempts.
 */
public class PaymentDAO {

    public long insert(Connection connection, Payment payment) throws SQLException {
        String sql = """
                INSERT INTO payments (booking_id, method, amount, status, transaction_ref,
                                      masked_detail, paid_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, payment.getBookingId());
            statement.setString(2, payment.getMethod().name());
            statement.setDouble(3, payment.getAmount().doubleValue());
            statement.setString(4, payment.getStatus().name());
            statement.setString(5, payment.getTransactionRef());
            statement.setString(6, payment.getMaskedDetail());
            statement.setString(7, payment.getPaidAt() == null ? null : DateTimeUtils.toDb(payment.getPaidAt()));
            statement.setString(8, DateTimeUtils.toDb(payment.getCreatedAt() == null
                    ? DateTimeUtils.now() : payment.getCreatedAt()));
            statement.executeUpdate();
            long id = DaoUtils.insertAndReturnId(statement);
            payment.setId(id);
            return id;
        }
    }

    public Optional<Payment> findLatestByBookingId(long bookingId) {
        List<Payment> payments = findByBookingId(bookingId);
        return payments.isEmpty() ? Optional.empty() : Optional.of(payments.get(0));
    }

    public List<Payment> findByBookingId(long bookingId) {
        List<Payment> payments = new ArrayList<>();
        String sql = """
                SELECT id, booking_id, method, amount, status, transaction_ref, masked_detail,
                       paid_at, created_at
                FROM payments WHERE booking_id = ? ORDER BY id DESC
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, bookingId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    Payment payment = new Payment();
                    payment.setId(rs.getLong("id"));
                    payment.setBookingId(rs.getLong("booking_id"));
                    payment.setMethod(PaymentMethod.valueOf(rs.getString("method")));
                    payment.setAmount(DaoUtils.money(rs, "amount"));
                    payment.setStatus(PaymentStatus.valueOf(rs.getString("status")));
                    payment.setTransactionRef(rs.getString("transaction_ref"));
                    payment.setMaskedDetail(rs.getString("masked_detail"));
                    payment.setPaidAt(DateTimeUtils.fromDb(rs.getString("paid_at")));
                    payment.setCreatedAt(DateTimeUtils.fromDb(rs.getString("created_at")));
                    payments.add(payment);
                }
            }
            return payments;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load payments", e);
        }
    }

    public int countSuccessful() {
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT COUNT(*) FROM payments WHERE status = 'SUCCESS'");
             ResultSet rs = statement.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to count payments", e);
        }
    }
}
