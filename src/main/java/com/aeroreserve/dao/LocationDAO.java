package com.aeroreserve.dao;

import com.aeroreserve.config.Database;
import com.aeroreserve.model.Location;
import com.aeroreserve.utils.DataAccessException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Persistence operations for airports/cities.
 */
public class LocationDAO {

    public List<Location> findAll() {
        List<Location> locations = new ArrayList<>();
        String sql = "SELECT id, city, airport_code, country FROM locations ORDER BY city";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                locations.add(map(rs));
            }
            return locations;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load locations", e);
        }
    }

    public Optional<Location> findById(long id) {
        String sql = "SELECT id, city, airport_code, country FROM locations WHERE id = ?";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load location", e);
        }
    }

    public long insert(Location location) {
        String sql = "INSERT INTO locations (city, airport_code, country) VALUES (?, ?, ?)";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, location.getCity());
            statement.setString(2, location.getAirportCode());
            statement.setString(3, location.getCountry());
            statement.executeUpdate();
            long id = DaoUtils.insertAndReturnId(statement);
            location.setId(id);
            return id;
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE")) {
                throw new DataAccessException("An airport with this code already exists.", e);
            }
            throw new DataAccessException("Unable to add location", e);
        }
    }

    public void update(Location location) {
        String sql = "UPDATE locations SET city = ?, airport_code = ?, country = ? WHERE id = ?";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, location.getCity());
            statement.setString(2, location.getAirportCode());
            statement.setString(3, location.getCountry());
            statement.setLong(4, location.getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE")) {
                throw new DataAccessException("An airport with this code already exists.", e);
            }
            throw new DataAccessException("Unable to update location", e);
        }
    }

    public void delete(long id) {
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM locations WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Unable to delete location", e);
        }
    }

    public boolean isUsedByFlight(long id) {
        String sql = "SELECT COUNT(*) FROM flights WHERE origin_id = ? OR destination_id = ?";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.setLong(2, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Unable to check location usage", e);
        }
    }

    public int countAll() {
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM locations");
             ResultSet rs = statement.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to count locations", e);
        }
    }

    private Location map(ResultSet rs) throws SQLException {
        Location location = new Location();
        location.setId(rs.getLong("id"));
        location.setCity(rs.getString("city"));
        location.setAirportCode(rs.getString("airport_code"));
        location.setCountry(rs.getString("country"));
        return location;
    }
}
