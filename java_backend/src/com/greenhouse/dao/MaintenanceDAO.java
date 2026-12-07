package com.greenhouse.dao;

import com.greenhouse.db.DatabaseConnection;
import com.greenhouse.model.Maintenance;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC Data Access Object for Maintenance table.
 */
public class MaintenanceDAO implements CrudDAO<Maintenance> {

    @Override
    public Maintenance create(Maintenance m) throws SQLException {
        String sql = "INSERT INTO maintenance (greenhouse_id, employee_id, task_title, task_type, "
                + "priority, scheduled_date, completed_date, status, cost, notes) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (m.getGreenhouseId() == null) {
                ps.setNull(1, Types.INTEGER);
            } else {
                ps.setInt(1, m.getGreenhouseId());
            }
            if (m.getEmployeeId() == null) {
                ps.setNull(2, Types.INTEGER);
            } else {
                ps.setInt(2, m.getEmployeeId());
            }
            ps.setString(3, m.getTaskTitle());
            ps.setString(4, m.getTaskType());
            ps.setString(5, m.getPriority());
            ps.setDate(6, Date.valueOf(m.getScheduledDate()));
            if (m.getCompletedDate() == null || m.getCompletedDate().isEmpty()) {
                ps.setNull(7, Types.DATE);
            } else {
                ps.setDate(7, Date.valueOf(m.getCompletedDate()));
            }
            ps.setString(8, m.getStatus());
            ps.setDouble(9, m.getCost());
            ps.setString(10, m.getNotes());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    m.setId(keys.getInt(1));
                }
            }
            return m;
        }
    }

    @Override
    public Optional<Maintenance> findById(int id) throws SQLException {
        String sql = "SELECT m.*, g.name AS greenhouse_name, e.full_name AS employee_name "
                + "FROM maintenance m "
                + "LEFT JOIN greenhouses g ON m.greenhouse_id = g.greenhouse_id "
                + "LEFT JOIN employees e ON m.employee_id = e.employee_id "
                + "WHERE m.maintenance_id = ?";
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
    public List<Maintenance> findAll() throws SQLException {
        List<Maintenance> list = new ArrayList<>();
        String sql = "SELECT m.*, g.name AS greenhouse_name, e.full_name AS employee_name "
                + "FROM maintenance m "
                + "LEFT JOIN greenhouses g ON m.greenhouse_id = g.greenhouse_id "
                + "LEFT JOIN employees e ON m.employee_id = e.employee_id "
                + "ORDER BY m.scheduled_date ASC, m.maintenance_id ASC";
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
    public boolean update(Maintenance m) throws SQLException {
        String sql = "UPDATE maintenance SET greenhouse_id=?, employee_id=?, task_title=?, task_type=?, "
                + "priority=?, scheduled_date=?, completed_date=?, status=?, cost=?, notes=? "
                + "WHERE maintenance_id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (m.getGreenhouseId() == null) {
                ps.setNull(1, Types.INTEGER);
            } else {
                ps.setInt(1, m.getGreenhouseId());
            }
            if (m.getEmployeeId() == null) {
                ps.setNull(2, Types.INTEGER);
            } else {
                ps.setInt(2, m.getEmployeeId());
            }
            ps.setString(3, m.getTaskTitle());
            ps.setString(4, m.getTaskType());
            ps.setString(5, m.getPriority());
            ps.setDate(6, Date.valueOf(m.getScheduledDate()));
            if (m.getCompletedDate() == null || m.getCompletedDate().isEmpty()) {
                ps.setNull(7, Types.DATE);
            } else {
                ps.setDate(7, Date.valueOf(m.getCompletedDate()));
            }
            ps.setString(8, m.getStatus());
            ps.setDouble(9, m.getCost());
            ps.setString(10, m.getNotes());
            ps.setInt(11, m.getId());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM maintenance WHERE maintenance_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private Maintenance mapRow(ResultSet rs) throws SQLException {
        Maintenance m = new Maintenance();
        m.setId(rs.getInt("maintenance_id"));
        int ghId = rs.getInt("greenhouse_id");
        m.setGreenhouseId(rs.wasNull() ? null : ghId);
        m.setGreenhouseName(rs.getString("greenhouse_name"));
        int empId = rs.getInt("employee_id");
        m.setEmployeeId(rs.wasNull() ? null : empId);
        m.setEmployeeName(rs.getString("employee_name"));
        m.setTaskTitle(rs.getString("task_title"));
        m.setTaskType(rs.getString("task_type"));
        m.setPriority(rs.getString("priority"));
        m.setScheduledDate(rs.getDate("scheduled_date").toString());
        Date comp = rs.getDate("completed_date");
        m.setCompletedDate(comp != null ? comp.toString() : null);
        m.setStatus(rs.getString("status"));
        m.setCost(rs.getDouble("cost"));
        m.setNotes(rs.getString("notes"));
        return m;
    }
}
