package com.greenhouse.dao;

import com.greenhouse.db.DatabaseConnection;
import com.greenhouse.model.Inventory;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC Data Access Object for Inventory table.
 */
public class InventoryDAO implements CrudDAO<Inventory> {

    @Override
    public Inventory create(Inventory item) throws SQLException {
        String sql = "INSERT INTO inventory (sku, item_name, category, quantity, unit, reorder_level, "
                + "unit_cost, supplier, greenhouse_id, last_restocked) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, item.getSku());
            ps.setString(2, item.getItemName());
            ps.setString(3, item.getCategory());
            ps.setInt(4, item.getQuantity());
            ps.setString(5, item.getUnit());
            ps.setInt(6, item.getReorderLevel());
            ps.setDouble(7, item.getUnitCost());
            ps.setString(8, item.getSupplier());
            if (item.getGreenhouseId() == null) {
                ps.setNull(9, Types.INTEGER);
            } else {
                ps.setInt(9, item.getGreenhouseId());
            }
            ps.setDate(10, Date.valueOf(item.getLastRestocked()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    item.setId(keys.getInt(1));
                }
            }
            return item;
        }
    }

    @Override
    public Optional<Inventory> findById(int id) throws SQLException {
        String sql = "SELECT i.*, g.name AS greenhouse_name FROM inventory i "
                + "LEFT JOIN greenhouses g ON i.greenhouse_id = g.greenhouse_id "
                + "WHERE i.item_id = ?";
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
    public List<Inventory> findAll() throws SQLException {
        List<Inventory> list = new ArrayList<>();
        String sql = "SELECT i.*, g.name AS greenhouse_name FROM inventory i "
                + "LEFT JOIN greenhouses g ON i.greenhouse_id = g.greenhouse_id "
                + "ORDER BY i.item_id ASC";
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
    public boolean update(Inventory item) throws SQLException {
        String sql = "UPDATE inventory SET sku=?, item_name=?, category=?, quantity=?, unit=?, "
                + "reorder_level=?, unit_cost=?, supplier=?, greenhouse_id=?, last_restocked=? "
                + "WHERE item_id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, item.getSku());
            ps.setString(2, item.getItemName());
            ps.setString(3, item.getCategory());
            ps.setInt(4, item.getQuantity());
            ps.setString(5, item.getUnit());
            ps.setInt(6, item.getReorderLevel());
            ps.setDouble(7, item.getUnitCost());
            ps.setString(8, item.getSupplier());
            if (item.getGreenhouseId() == null) {
                ps.setNull(9, Types.INTEGER);
            } else {
                ps.setInt(9, item.getGreenhouseId());
            }
            ps.setDate(10, Date.valueOf(item.getLastRestocked()));
            ps.setInt(11, item.getId());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM inventory WHERE item_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private Inventory mapRow(ResultSet rs) throws SQLException {
        Inventory item = new Inventory();
        item.setId(rs.getInt("item_id"));
        item.setSku(rs.getString("sku"));
        item.setItemName(rs.getString("item_name"));
        item.setCategory(rs.getString("category"));
        item.setQuantity(rs.getInt("quantity"));
        item.setUnit(rs.getString("unit"));
        item.setReorderLevel(rs.getInt("reorder_level"));
        item.setUnitCost(rs.getDouble("unit_cost"));
        item.setSupplier(rs.getString("supplier"));
        int ghId = rs.getInt("greenhouse_id");
        item.setGreenhouseId(rs.wasNull() ? null : ghId);
        item.setGreenhouseName(rs.getString("greenhouse_name"));
        item.setLastRestocked(rs.getDate("last_restocked").toString());
        return item;
    }
}
