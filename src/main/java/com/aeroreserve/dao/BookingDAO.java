package com.aeroreserve.dao;

import com.aeroreserve.config.Database;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingAddOn;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.Cancellation;
import com.aeroreserve.model.CancellationStatus;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightStatus;
import com.aeroreserve.model.Gender;
import com.aeroreserve.model.Location;
import com.aeroreserve.model.Passenger;
import com.aeroreserve.model.Payment;
import com.aeroreserve.model.PaymentMethod;
import com.aeroreserve.model.PaymentStatus;
import com.aeroreserve.model.SeatClass;
import com.aeroreserve.utils.DataAccessException;
import com.aeroreserve.utils.DateTimeUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Booking persistence. Read methods assemble the booking aggregate (flight, passengers, add-ons,
 * latest payment and cancellation) so the UI can render a full reservation.
 */
public class BookingDAO {

    private static final String SELECT = """
            SELECT b.id, b.pnr, b.user_id, b.flight_id, b.status, b.base_fare, b.taxes,
                   b.addon_total, b.total_amount, b.passenger_count, b.contact_email,
                   b.contact_phone, b.created_at, b.updated_at,
                   u.full_name AS customer_name, u.email AS customer_email,
                   f.flight_number, f.airline, f.departure_time, f.arrival_time,
                   f.duration_minutes, f.base_price, f.business_seats, f.economy_seats,
                   f.available_seats, f.status AS flight_status,
                   o.city AS origin_city, o.airport_code AS origin_code, o.country AS origin_country,
                   d.city AS destination_city, d.airport_code AS destination_code,
                   d.country AS destination_country,
                   p.id AS payment_id, p.method AS payment_method, p.amount AS payment_amount,
                   p.status AS payment_status, p.transaction_ref, p.masked_detail,
                   p.paid_at AS payment_paid_at, p.created_at AS payment_created_at,
                   c.id AS cancellation_id, c.status AS cancellation_status,
                   c.refund_amount, c.cancellation_fee, c.reason AS cancellation_reason,
                   c.requested_at AS cancellation_requested_at,
                   c.processed_at AS cancellation_processed_at
            FROM bookings b
            JOIN users u ON u.id = b.user_id
            JOIN flights f ON f.id = b.flight_id
            JOIN locations o ON o.id = f.origin_id
            JOIN locations d ON d.id = f.destination_id
            LEFT JOIN payments p ON p.id = (
                SELECT id FROM payments WHERE booking_id = b.id ORDER BY id DESC LIMIT 1
            )
            LEFT JOIN cancellations c ON c.booking_id = b.id
            """;

    public long insert(Connection connection, Booking booking, List<Passenger> passengers,
                       List<BookingAddOn> addOns) throws SQLException {
        LocalDateTime now = DateTimeUtils.now();
        String sql = """
                INSERT INTO bookings (pnr, user_id, flight_id, status, base_fare, taxes,
                                      addon_total, total_amount, passenger_count,
                                      contact_email, contact_phone, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (booking.getPnr() == null) {
                statement.setNull(1, Types.VARCHAR);
            } else {
                statement.setString(1, booking.getPnr());
            }
            statement.setLong(2, booking.getUserId());
            statement.setLong(3, booking.getFlightId());
            statement.setString(4, booking.getStatus().name());
            statement.setDouble(5, booking.getBaseFare().doubleValue());
            statement.setDouble(6, booking.getTaxes().doubleValue());
            statement.setDouble(7, booking.getAddOnTotal().doubleValue());
            statement.setDouble(8, booking.getTotalAmount().doubleValue());
            statement.setInt(9, booking.getPassengerCount());
            statement.setString(10, booking.getContactEmail());
            statement.setString(11, booking.getContactPhone());
            statement.setString(12, DateTimeUtils.toDb(now));
            statement.setString(13, DateTimeUtils.toDb(now));
            statement.executeUpdate();
            long bookingId = DaoUtils.insertAndReturnId(statement);
            booking.setId(bookingId);
            booking.setCreatedAt(now);
            booking.setUpdatedAt(now);
            insertPassengers(connection, bookingId, passengers);
            insertAddOns(connection, bookingId, addOns);
            return bookingId;
        }
    }

    private void insertPassengers(Connection connection, long bookingId,
                                  List<Passenger> passengers) throws SQLException {
        String sql = """
                INSERT INTO booking_passengers (booking_id, full_name, age, gender, email, phone,
                                                passport_no, seat_id, seat_number, seat_class, ticket_price)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (Passenger passenger : passengers) {
                statement.setLong(1, bookingId);
                statement.setString(2, passenger.getFullName());
                statement.setInt(3, passenger.getAge());
                statement.setString(4, passenger.getGender().name());
                statement.setString(5, passenger.getEmail());
                statement.setString(6, passenger.getPhone());
                if (passenger.getPassportNumber() == null) {
                    statement.setNull(7, Types.VARCHAR);
                } else {
                    statement.setString(7, passenger.getPassportNumber());
                }
                if (passenger.getSeatId() == null) {
                    statement.setNull(8, Types.INTEGER);
                } else {
                    statement.setLong(8, passenger.getSeatId());
                }
                if (passenger.getSeatNumber() == null) {
                    statement.setNull(9, Types.VARCHAR);
                } else {
                    statement.setString(9, passenger.getSeatNumber());
                }
                if (passenger.getSeatClass() == null) {
                    statement.setNull(10, Types.VARCHAR);
                } else {
                    statement.setString(10, passenger.getSeatClass().name());
                }
                statement.setDouble(11, passenger.getTicketPrice().doubleValue());
                statement.executeUpdate();
                passenger.setId(DaoUtils.insertAndReturnId(statement));
                passenger.setBookingId(bookingId);
            }
        }
    }

    private void insertAddOns(Connection connection, long bookingId,
                              List<BookingAddOn> addOns) throws SQLException {
        String sql = """
                INSERT INTO booking_addons (booking_id, add_on_id, add_on_name, quantity, unit_price, amount)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (BookingAddOn addOn : addOns) {
                statement.setLong(1, bookingId);
                statement.setLong(2, addOn.getAddOnId());
                statement.setString(3, addOn.getAddOnName());
                statement.setInt(4, addOn.getQuantity());
                statement.setDouble(5, addOn.getUnitPrice().doubleValue());
                statement.setDouble(6, addOn.getAmount().doubleValue());
                statement.executeUpdate();
                addOn.setId(DaoUtils.insertAndReturnId(statement));
                addOn.setBookingId(bookingId);
            }
        }
    }

    public Optional<Booking> findById(long id) {
        List<Booking> bookings = query(SELECT + " WHERE b.id = ?", statement -> statement.setLong(1, id));
        if (bookings.isEmpty()) {
            return Optional.empty();
        }
        Booking booking = bookings.get(0);
        attachDetails(booking);
        return Optional.of(booking);
    }

    public Optional<Booking> findByPnr(String pnr) {
        if (pnr == null || pnr.isBlank()) {
            return Optional.empty();
        }
        List<Booking> bookings = query(SELECT + " WHERE b.pnr = ?",
                statement -> statement.setString(1, pnr.trim().toUpperCase()));
        if (bookings.isEmpty()) {
            return Optional.empty();
        }
        Booking booking = bookings.get(0);
        attachDetails(booking);
        return Optional.of(booking);
    }

    public List<Booking> findByUserId(long userId) {
        List<Booking> bookings = query(SELECT + " WHERE b.user_id = ? ORDER BY b.created_at DESC",
                statement -> statement.setLong(1, userId));
        bookings.forEach(this::attachDetails);
        return bookings;
    }

    public List<Booking> findAll() {
        List<Booking> bookings = query(SELECT + " ORDER BY b.created_at DESC", statement -> {
        });
        bookings.forEach(this::attachDetails);
        return bookings;
    }

    public List<Booking> findRecent(int limit) {
        List<Booking> bookings = query(SELECT + " ORDER BY b.created_at DESC LIMIT ?",
                statement -> statement.setInt(1, limit));
        bookings.forEach(this::attachDetails);
        return bookings;
    }

    public List<Booking> findPendingCreatedBefore(LocalDateTime cutoff) {
        return query(SELECT + " WHERE b.status = 'PENDING_PAYMENT' AND b.created_at < ?",
                statement -> statement.setString(1, DateTimeUtils.toDb(cutoff)));
    }

    public boolean existsPnr(String pnr) {
        try (Connection connection = Database.getConnection()) {
            return existsPnr(connection, pnr);
        } catch (SQLException e) {
            throw new DataAccessException("Unable to verify PNR", e);
        }
    }

    public boolean existsPnr(Connection connection, String pnr) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM bookings WHERE pnr = ?")) {
            statement.setString(1, pnr);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    /**
     * Atomically confirms a pending booking and assigns its PNR.
     */
    public boolean confirmWithPnr(Connection connection, long bookingId, String pnr) throws SQLException {
        String sql = """
                UPDATE bookings
                SET pnr = ?, status = 'CONFIRMED', updated_at = ?
                WHERE id = ? AND status = 'PENDING_PAYMENT'
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, pnr);
            statement.setString(2, DateTimeUtils.toDb(DateTimeUtils.now()));
            statement.setLong(3, bookingId);
            return statement.executeUpdate() == 1;
        }
    }

    public boolean updateStatus(Connection connection, long bookingId, BookingStatus expected,
                                BookingStatus newStatus) throws SQLException {
        String sql = "UPDATE bookings SET status = ?, updated_at = ? WHERE id = ? AND status = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newStatus.name());
            statement.setString(2, DateTimeUtils.toDb(DateTimeUtils.now()));
            statement.setLong(3, bookingId);
            statement.setString(4, expected.name());
            return statement.executeUpdate() == 1;
        }
    }

    public void attachDetails(Booking booking) {
        booking.setPassengers(loadPassengers(booking.getId()));
        booking.setAddOns(loadAddOns(booking.getId()));
    }

    public List<Passenger> loadPassengers(long bookingId) {
        List<Passenger> passengers = new ArrayList<>();
        String sql = """
                SELECT id, booking_id, full_name, age, gender, email, phone, passport_no,
                       seat_id, seat_number, seat_class, ticket_price
                FROM booking_passengers WHERE booking_id = ? ORDER BY id
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, bookingId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    Passenger passenger = new Passenger();
                    passenger.setId(rs.getLong("id"));
                    passenger.setBookingId(rs.getLong("booking_id"));
                    passenger.setFullName(rs.getString("full_name"));
                    passenger.setAge(rs.getInt("age"));
                    passenger.setGender(Gender.valueOf(rs.getString("gender")));
                    passenger.setEmail(rs.getString("email"));
                    passenger.setPhone(rs.getString("phone"));
                    passenger.setPassportNumber(rs.getString("passport_no"));
                    passenger.setSeatId(DaoUtils.nullableLong(rs, "seat_id"));
                    passenger.setSeatNumber(rs.getString("seat_number"));
                    String seatClass = rs.getString("seat_class");
                    if (seatClass != null) {
                        passenger.setSeatClass(SeatClass.valueOf(seatClass));
                    }
                    passenger.setTicketPrice(DaoUtils.money(rs, "ticket_price"));
                    passengers.add(passenger);
                }
            }
            return passengers;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load booking passengers", e);
        }
    }

    public List<BookingAddOn> loadAddOns(long bookingId) {
        List<BookingAddOn> addOns = new ArrayList<>();
        String sql = """
                SELECT id, booking_id, add_on_id, add_on_name, quantity, unit_price, amount
                FROM booking_addons WHERE booking_id = ? ORDER BY id
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, bookingId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    BookingAddOn addOn = new BookingAddOn();
                    addOn.setId(rs.getLong("id"));
                    addOn.setBookingId(rs.getLong("booking_id"));
                    addOn.setAddOnId(rs.getLong("add_on_id"));
                    addOn.setAddOnName(rs.getString("add_on_name"));
                    addOn.setQuantity(rs.getInt("quantity"));
                    addOn.setUnitPrice(DaoUtils.money(rs, "unit_price"));
                    addOn.setAmount(DaoUtils.money(rs, "amount"));
                    addOns.add(addOn);
                }
            }
            return addOns;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load booking add-ons", e);
        }
    }

    private List<Booking> query(String sql, StatementBinder binder) {
        List<Booking> bookings = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    bookings.add(map(rs));
                }
            }
            return bookings;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load bookings", e);
        }
    }

    private Booking map(ResultSet rs) throws SQLException {
        Booking booking = new Booking();
        booking.setId(rs.getLong("id"));
        booking.setPnr(rs.getString("pnr"));
        booking.setUserId(rs.getLong("user_id"));
        booking.setFlightId(rs.getLong("flight_id"));
        booking.setStatus(BookingStatus.valueOf(rs.getString("status")));
        booking.setBaseFare(DaoUtils.money(rs, "base_fare"));
        booking.setTaxes(DaoUtils.money(rs, "taxes"));
        booking.setAddOnTotal(DaoUtils.money(rs, "addon_total"));
        booking.setTotalAmount(DaoUtils.money(rs, "total_amount"));
        booking.setPassengerCount(rs.getInt("passenger_count"));
        booking.setContactEmail(rs.getString("contact_email"));
        booking.setContactPhone(rs.getString("contact_phone"));
        booking.setCreatedAt(DateTimeUtils.fromDb(rs.getString("created_at")));
        booking.setUpdatedAt(DateTimeUtils.fromDb(rs.getString("updated_at")));
        booking.setCustomerName(rs.getString("customer_name"));
        booking.setCustomerEmail(rs.getString("customer_email"));

        Flight flight = new Flight();
        flight.setId(rs.getLong("flight_id"));
        flight.setFlightNumber(rs.getString("flight_number"));
        flight.setAirline(rs.getString("airline"));
        flight.setDepartureTime(DateTimeUtils.fromDb(rs.getString("departure_time")));
        flight.setArrivalTime(DateTimeUtils.fromDb(rs.getString("arrival_time")));
        flight.setDurationMinutes(rs.getInt("duration_minutes"));
        flight.setBasePrice(DaoUtils.money(rs, "base_price"));
        flight.setBusinessSeats(rs.getInt("business_seats"));
        flight.setEconomySeats(rs.getInt("economy_seats"));
        flight.setAvailableSeats(rs.getInt("available_seats"));
        flight.setStatus(FlightStatus.valueOf(rs.getString("flight_status")));

        Location origin = new Location();
        origin.setId(0);
        origin.setCity(rs.getString("origin_city"));
        origin.setAirportCode(rs.getString("origin_code"));
        origin.setCountry(rs.getString("origin_country"));
        flight.setOrigin(origin);

        Location destination = new Location();
        destination.setCity(rs.getString("destination_city"));
        destination.setAirportCode(rs.getString("destination_code"));
        destination.setCountry(rs.getString("destination_country"));
        flight.setDestination(destination);
        booking.setFlight(flight);

        long paymentId = rs.getLong("payment_id");
        if (!rs.wasNull()) {
            Payment payment = new Payment();
            payment.setId(paymentId);
            payment.setBookingId(booking.getId());
            payment.setMethod(PaymentMethod.valueOf(rs.getString("payment_method")));
            payment.setAmount(DaoUtils.money(rs, "payment_amount"));
            payment.setStatus(PaymentStatus.valueOf(rs.getString("payment_status")));
            payment.setTransactionRef(rs.getString("transaction_ref"));
            payment.setMaskedDetail(rs.getString("masked_detail"));
            payment.setPaidAt(DateTimeUtils.fromDb(rs.getString("payment_paid_at")));
            payment.setCreatedAt(DateTimeUtils.fromDb(rs.getString("payment_created_at")));
            booking.setPayment(payment);
        }

        long cancellationId = rs.getLong("cancellation_id");
        if (!rs.wasNull()) {
            Cancellation cancellation = new Cancellation();
            cancellation.setId(cancellationId);
            cancellation.setBookingId(booking.getId());
            cancellation.setStatus(CancellationStatus.valueOf(rs.getString("cancellation_status")));
            cancellation.setRefundAmount(DaoUtils.money(rs, "refund_amount"));
            cancellation.setCancellationFee(DaoUtils.money(rs, "cancellation_fee"));
            cancellation.setReason(rs.getString("cancellation_reason"));
            cancellation.setRequestedAt(DateTimeUtils.fromDb(rs.getString("cancellation_requested_at")));
            cancellation.setProcessedAt(DateTimeUtils.fromDb(rs.getString("cancellation_processed_at")));
            booking.setCancellation(cancellation);
        }
        return booking;
    }

    @FunctionalInterface
    private interface StatementBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }
}
