package com.greenhouse.dao;

import com.greenhouse.db.DatabaseConnection;
import com.greenhouse.model.Plant;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC Data Access Object for Plants table.
 */
public class PlantDAO implements CrudDAO<Plant> {

    @Override
    public Plant create(Plant p) throws SQLException {
        String sql = "INSERT INTO plants (common_name, scientific_name, category, greenhouse_id, "
                + "growth_stage, health_score, watering_frequency_days, water_amount_ml, "
                + "last_watered_date, next_watering_date, planted_date, notes) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, p.getCommonName());
            ps.setString(2, p.getScientificName());
            ps.setString(3, p.getCategory());
            if (p.getGreenhouseId() == null) {
                ps.setNull(4, Types.INTEGER);
            } else {
                ps.setInt(4, p.getGreenhouseId());
            }
            ps.setString(5, p.getGrowthStage());
            ps.setInt(6, p.getHealthScore());
            ps.setInt(7, p.getWateringFrequencyDays());
            ps.setInt(8, p.getWaterAmountMl());
            ps.setDate(9, Date.valueOf(p.getLastWateredDate()));
            ps.setDate(10, Date.valueOf(p.getNextWateringDate()));
            ps.setDate(11, Date.valueOf(p.getPlantedDate()));
            ps.setString(12, p.getNotes());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    p.setId(keys.getInt(1));
                }
            }
            return p;
        }
    }

    @Override
    public Optional<Plant> findById(int id) throws SQLException {
        String sql = "SELECT p.*, g.name AS greenhouse_name FROM plants p "
                + "LEFT JOIN greenhouses g ON p.greenhouse_id = g.greenhouse_id "
                + "WHERE p.plant_id = ?";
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
    public List<Plant> findAll() throws SQLException {
        List<Plant> list = new ArrayList<>();
        String sql = "SELECT p.*, g.name AS greenhouse_name FROM plants p "
                + "LEFT JOIN greenhouses g ON p.greenhouse_id = g.greenhouse_id "
                + "ORDER BY p.plant_id ASC";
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
    public boolean update(Plant p) throws SQLException {
        String sql = "UPDATE plants SET common_name=?, scientific_name=?, category=?, greenhouse_id=?, "
                + "growth_stage=?, health_score=?, watering_frequency_days=?, water_amount_ml=?, "
                + "last_watered_date=?, next_watering_date=?, planted_date=?, notes=? "
                + "WHERE plant_id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getCommonName());
            ps.setString(2, p.getScientificName());
            ps.setString(3, p.getCategory());
            if (p.getGreenhouseId() == null) {
                ps.setNull(4, Types.INTEGER);
            } else {
                ps.setInt(4, p.getGreenhouseId());
            }
            ps.setString(5, p.getGrowthStage());
            ps.setInt(6, p.getHealthScore());
            ps.setInt(7, p.getWateringFrequencyDays());
            ps.setInt(8, p.getWaterAmountMl());
            ps.setDate(9, Date.valueOf(p.getLastWateredDate()));
            ps.setDate(10, Date.valueOf(p.getNextWateringDate()));
            ps.setDate(11, Date.valueOf(p.getPlantedDate()));
            ps.setString(12, p.getNotes());
            ps.setInt(13, p.getId());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM plants WHERE plant_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private Plant mapRow(ResultSet rs) throws SQLException {
        Plant p = new Plant();
        p.setId(rs.getInt("plant_id"));
        p.setCommonName(rs.getString("common_name"));
        p.setScientificName(rs.getString("scientific_name"));
        p.setCategory(rs.getString("category"));
        int ghId = rs.getInt("greenhouse_id");
        p.setGreenhouseId(rs.wasNull() ? null : ghId);
        p.setGreenhouseName(rs.getString("greenhouse_name"));
        p.setGrowthStage(rs.getString("growth_stage"));
        p.setHealthScore(rs.getInt("health_score"));
        p.setWateringFrequencyDays(rs.getInt("watering_frequency_days"));
        p.setWaterAmountMl(rs.getInt("water_amount_ml"));
        p.setLastWateredDate(rs.getDate("last_watered_date").toString());
        p.setNextWateringDate(rs.getDate("next_watering_date").toString());
        p.setPlantedDate(rs.getDate("planted_date").toString());
        p.setNotes(rs.getString("notes"));
        return p;
    }
}
