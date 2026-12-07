package com.greenhouse.dao;

import com.greenhouse.db.DatabaseConnection;
import com.greenhouse.model.Greenhouse;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC Data Access Object for Greenhouses table.
 */
public class GreenhouseDAO implements CrudDAO<Greenhouse> {

    @Override
    public Greenhouse create(Greenhouse gh) throws SQLException {
        String sql = "INSERT INTO greenhouses (name, location, area_sqft, temperature_c, humidity_pct, climate_type, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, gh.getName());
            ps.setString(2, gh.getLocation());
            ps.setDouble(3, gh.getAreaSqft());
            ps.setDouble(4, gh.getTemperatureC());
            ps.setDouble(5, gh.getHumidityPct());
            ps.setString(6, gh.getClimateType());
            ps.setString(7, gh.getStatus());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    gh.setId(keys.getInt(1));
                }
            }
            return gh;
        }
    }

    @Override
    public Optional<Greenhouse> findById(int id) throws SQLException {
        String sql = "SELECT * FROM greenhouses WHERE greenhouse_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public List<Greenhouse> findAll() throws SQLException {
        List<Greenhouse> list = new ArrayList<>();
        String sql = "SELECT * FROM greenhouses ORDER BY greenhouse_id ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    @Override
    public boolean update(Greenhouse gh) throws SQLException {
        String sql = "UPDATE greenhouses SET name=?, location=?, area_sqft=?, temperature_c=?, "
                + "humidity_pct=?, climate_type=?, status=? WHERE greenhouse_id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, gh.getName());
            ps.setString(2, gh.getLocation());
            ps.setDouble(3, gh.getAreaSqft());
            ps.setDouble(4, gh.getTemperatureC());
            ps.setDouble(5, gh.getHumidityPct());
            ps.setString(6, gh.getClimateType());
            ps.setString(7, gh.getStatus());
            ps.setInt(8, gh.getId());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM greenhouses WHERE greenhouse_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private Greenhouse mapRow(ResultSet rs) throws SQLException {
        return new Greenhouse(
                rs.getInt("greenhouse_id"),
                rs.getString("name"),
                rs.getString("location"),
                rs.getDouble("area_sqft"),
                rs.getDouble("temperature_c"),
                rs.getDouble("humidity_pct"),
                rs.getString("climate_type"),
                rs.getString("status")
        );
    }
}
