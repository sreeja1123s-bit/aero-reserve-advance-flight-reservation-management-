package com.aeroreserve.dao;

import com.aeroreserve.config.Database;
import com.aeroreserve.model.AddOn;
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
 * Persistence operations for ancillary services.
 */
public class AddOnDAO {

    private static final String SELECT =
            "SELECT id, code, name, description, price, per_passenger, is_active FROM add_ons";

    public List<AddOn> findActive() {
        return query(SELECT + " WHERE is_active = 1 ORDER BY price");
    }

    public List<AddOn> findAll() {
        return query(SELECT + " ORDER BY is_active DESC, price");
    }

    private List<AddOn> query(String sql) {
        List<AddOn> addOns = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                addOns.add(map(rs));
            }
            return addOns;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load add-ons", e);
        }
    }

    public Optional<AddOn> findById(long id) {
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT + " WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Unable to load add-on", e);
        }
    }

    public long insert(AddOn addOn) {
        String sql = """
                INSERT INTO add_ons (code, name, description, price, per_passenger, is_active)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, addOn.getCode());
            statement.setString(2, addOn.getName());
            statement.setString(3, addOn.getDescription());
            statement.setDouble(4, addOn.getPrice().doubleValue());
            statement.setInt(5, addOn.isPerPassenger() ? 1 : 0);
            statement.setInt(6, addOn.isActive() ? 1 : 0);
            statement.executeUpdate();
            long id = DaoUtils.insertAndReturnId(statement);
            addOn.setId(id);
            return id;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to add service", e);
        }
    }

    public void update(AddOn addOn) {
        String sql = """
                UPDATE add_ons
                SET code = ?, name = ?, description = ?, price = ?, per_passenger = ?, is_active = ?
                WHERE id = ?
                """;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, addOn.getCode());
            statement.setString(2, addOn.getName());
            statement.setString(3, addOn.getDescription());
            statement.setDouble(4, addOn.getPrice().doubleValue());
            statement.setInt(5, addOn.isPerPassenger() ? 1 : 0);
            statement.setInt(6, addOn.isActive() ? 1 : 0);
            statement.setLong(7, addOn.getId());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Unable to update service", e);
        }
    }

    public int countAll() {
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM add_ons");
             ResultSet rs = statement.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new DataAccessException("Unable to count add-ons", e);
        }
    }

    private AddOn map(ResultSet rs) throws SQLException {
        AddOn addOn = new AddOn();
        addOn.setId(rs.getLong("id"));
        addOn.setCode(rs.getString("code"));
        addOn.setName(rs.getString("name"));
        addOn.setDescription(rs.getString("description"));
        addOn.setPrice(DaoUtils.money(rs, "price"));
        addOn.setPerPassenger(rs.getInt("per_passenger") == 1);
        addOn.setActive(rs.getInt("is_active") == 1);
        return addOn;
    }
}
