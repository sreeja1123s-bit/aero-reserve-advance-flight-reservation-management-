package com.aeroreserve.dao;

import com.aeroreserve.config.Database;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightStatus;
import com.aeroreserve.model.Location;
import com.aeroreserve.utils.DataAccessException;
import com.aeroreserve.utils.DateTimeUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Flight persistence and inventory queries.
 */
public class FlightDAO {

    private static final String SELECT_FLIGHT = """
            SELECT f.id, f.flight_number, f.airline, f.origin_id, f.destination_id,
                   f.departure_time, f.arrival_time, f.duration_minutes, f.base_price,
                   f.business_seats, f.economy_seats, f.available_seats, f.status,
                   o.city AS origin_city, o.airport_code AS origin_code, o.country AS origin_country,
                   d.city AS destination_city, d.airport_code AS destination_code,
                   d.country AS destination_country
            FROM flights f
            JOIN locations o ON o.id = f.origin_id
            JOIN locations d ON d.id = f.destination_id
            """;

    public List<Flight> search(String origin, String destination, LocalDate date, int passengers) {
        String sql = SELECT_FLIGHT + """
                WHERE f.status = 'SCHEDULED'
                  AND date(f.departure_time) = ?
                  AND f.departure_time > ?
                  AND f.available_seats >= ?
                  AND (lower(o.city) = lower(?) OR lower(o.airport_code) = lower(?))
                  AND (lower(d.city) = lower(?) OR lower(d.airport_code) = lower(?))
                ORDER BY f.departure_time, f.base_price
                """;
        List<Flight> flights = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, DateTimeUtils.toDb(date));
            statement.setString(2, DateTimeUtils.toDb(DateTimeUtils.now()));
            statement.setInt(3, passengers);
            statement.setString(4, origin);
            statement.setString(5, origin);
            statement.setString(6, destination);
            statement.setString(7, destination);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    flights.add(map(rs));
                }
            }
            return flights;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to search flights", e);
        }
    }

    public Optional<Flight> findById(long id) {
        try (Connection connection = Database.getConnection()) {
            return findById(connection, id);
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load flight", e);
        }
    }

    public Optional<Flight> findById(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_FLIGHT + " WHERE f.id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public List<Flight> findAll() {
        List<Flight> flights = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     SELECT_FLIGHT + " ORDER BY f.departure_time DESC");
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                flights.add(map(rs));
            }
            return flights;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load flights", e);
        }
    }

    public List<Flight> findUpcoming(int limit) {
        List<Flight> flights = new ArrayList<>();
        String sql = SELECT_FLIGHT + """
                WHERE f.departure_time > ? AND f.status = 'SCHEDULED'
                ORDER BY f.departure_time
                LIMIT ?
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, DateTimeUtils.toDb(DateTimeUtils.now()));
            statement.setInt(2, limit);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    flights.add(map(rs));
                }
            }
            return flights;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load upcoming flights", e);
        }
    }

    public long insert(Connection connection, Flight flight) throws SQLException {
        String sql = """
                INSERT INTO flights (flight_number, airline, origin_id, destination_id,
                                     departure_time, arrival_time, duration_minutes, base_price,
                                     business_seats, economy_seats, available_seats, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, flight.getFlightNumber());
            statement.setString(2, flight.getAirline());
            statement.setLong(3, flight.getOrigin().getId());
            statement.setLong(4, flight.getDestination().getId());
            statement.setString(5, DateTimeUtils.toDb(flight.getDepartureTime()));
            statement.setString(6, DateTimeUtils.toDb(flight.getArrivalTime()));
            statement.setInt(7, flight.getDurationMinutes());
            statement.setDouble(8, flight.getBasePrice().doubleValue());
            statement.setInt(9, flight.getBusinessSeats());
            statement.setInt(10, flight.getEconomySeats());
            statement.setInt(11, flight.getAvailableSeats());
            statement.setString(12, flight.getStatus().name());
            statement.executeUpdate();
            long id = DaoUtils.insertAndReturnId(statement);
            flight.setId(id);
            return id;
        }
    }

    public void update(Connection connection, Flight flight) throws SQLException {
        String sql = """
                UPDATE flights
                SET flight_number = ?, airline = ?, origin_id = ?, destination_id = ?,
                    departure_time = ?, arrival_time = ?, duration_minutes = ?, base_price = ?,
                    business_seats = ?, economy_seats = ?, available_seats = ?, status = ?
                WHERE id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, flight.getFlightNumber());
            statement.setString(2, flight.getAirline());
            statement.setLong(3, flight.getOrigin().getId());
            statement.setLong(4, flight.getDestination().getId());
            statement.setString(5, DateTimeUtils.toDb(flight.getDepartureTime()));
            statement.setString(6, DateTimeUtils.toDb(flight.getArrivalTime()));
            statement.setInt(7, flight.getDurationMinutes());
            statement.setDouble(8, flight.getBasePrice().doubleValue());
            statement.setInt(9, flight.getBusinessSeats());
            statement.setInt(10, flight.getEconomySeats());
            statement.setInt(11, flight.getAvailableSeats());
            statement.setString(12, flight.getStatus().name());
            statement.setLong(13, flight.getId());
            statement.executeUpdate();
        }
    }

    public void delete(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM flights WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    public boolean existsByNumberAndDeparture(Connection connection, String flightNumber,
                                              LocalDateTime departureTime) throws SQLException {
        String sql = "SELECT COUNT(*) FROM flights WHERE flight_number = ? AND departure_time = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, flightNumber);
            statement.setString(2, DateTimeUtils.toDb(departureTime));
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public boolean hasBookings(long flightId) {
        String sql = """
                SELECT COUNT(*) FROM bookings
                WHERE flight_id = ? AND status IN ('PENDING_PAYMENT', 'CONFIRMED')
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, flightId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Unable to check flight bookings", e);
        }
    }

    /**
     * Includes cancelled/expired bookings because the foreign key still protects them.
     */
    public boolean hasAnyBookings(long flightId) {
        String sql = "SELECT COUNT(*) FROM bookings WHERE flight_id = ?";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, flightId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Unable to check flight bookings", e);
        }
    }

    /**
     * Atomically deducts seats; returns false if the inventory is insufficient.
     */
    public boolean decrementSeats(Connection connection, long flightId, int count) throws SQLException {
        String sql = """
                UPDATE flights SET available_seats = available_seats - ?
                WHERE id = ? AND available_seats >= ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, count);
            statement.setLong(2, flightId);
            statement.setInt(3, count);
            return statement.executeUpdate() == 1;
        }
    }

    public void recomputeAvailableSeats(Connection connection, long flightId) throws SQLException {
        String sql = """
                UPDATE flights
                SET available_seats = (SELECT COUNT(*) FROM seats
                                       WHERE flight_id = ? AND is_available = 1)
                WHERE id = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, flightId);
            statement.setLong(2, flightId);
            statement.executeUpdate();
        }
    }

    public int countAll() {
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM flights");
             ResultSet rs = statement.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to count flights", e);
        }
    }

    private Flight map(ResultSet rs) throws SQLException {
        Flight flight = new Flight();
        flight.setId(rs.getLong("id"));
        flight.setFlightNumber(rs.getString("flight_number"));
        flight.setAirline(rs.getString("airline"));
        flight.setDepartureTime(DateTimeUtils.fromDb(rs.getString("departure_time")));
        flight.setArrivalTime(DateTimeUtils.fromDb(rs.getString("arrival_time")));
        flight.setDurationMinutes(rs.getInt("duration_minutes"));
        flight.setBasePrice(DaoUtils.money(rs, "base_price"));
        flight.setBusinessSeats(rs.getInt("business_seats"));
        flight.setEconomySeats(rs.getInt("economy_seats"));
        flight.setAvailableSeats(rs.getInt("available_seats"));
        flight.setStatus(FlightStatus.valueOf(rs.getString("status")));

        Location origin = new Location();
        origin.setId(rs.getLong("origin_id"));
        origin.setCity(rs.getString("origin_city"));
        origin.setAirportCode(rs.getString("origin_code"));
        origin.setCountry(rs.getString("origin_country"));
        flight.setOrigin(origin);

        Location destination = new Location();
        destination.setId(rs.getLong("destination_id"));
        destination.setCity(rs.getString("destination_city"));
        destination.setAirportCode(rs.getString("destination_code"));
        destination.setCountry(rs.getString("destination_country"));
        flight.setDestination(destination);
        return flight;
    }
}
