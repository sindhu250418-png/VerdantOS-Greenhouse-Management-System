package com.greenhouse.dao;

import com.greenhouse.db.DatabaseConnection;
import com.greenhouse.model.Employee;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC Data Access Object for Employees table.
 */
public class EmployeeDAO implements CrudDAO<Employee> {

    @Override
    public Employee create(Employee emp) throws SQLException {
        String sql = "INSERT INTO employees (full_name, role, department, email, phone, "
                + "assigned_greenhouse_id, shift_timing, hire_date, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, emp.getFullName());
            ps.setString(2, emp.getRole());
            ps.setString(3, emp.getDepartment());
            ps.setString(4, emp.getEmail());
            ps.setString(5, emp.getPhone());
            if (emp.getAssignedGreenhouseId() == null) {
                ps.setNull(6, Types.INTEGER);
            } else {
                ps.setInt(6, emp.getAssignedGreenhouseId());
            }
            ps.setString(7, emp.getShiftTiming());
            ps.setDate(8, Date.valueOf(emp.getHireDate()));
            ps.setString(9, emp.getStatus());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    emp.setId(keys.getInt(1));
                }
            }
            return emp;
        }
    }

    @Override
    public Optional<Employee> findById(int id) throws SQLException {
        String sql = "SELECT e.*, g.name AS greenhouse_name FROM employees e "
                + "LEFT JOIN greenhouses g ON e.assigned_greenhouse_id = g.greenhouse_id "
                + "WHERE e.employee_id = ?";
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
    public List<Employee> findAll() throws SQLException {
        List<Employee> list = new ArrayList<>();
        String sql = "SELECT e.*, g.name AS greenhouse_name FROM employees e "
                + "LEFT JOIN greenhouses g ON e.assigned_greenhouse_id = g.greenhouse_id "
                + "ORDER BY e.employee_id ASC";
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
    public boolean update(Employee emp) throws SQLException {
        String sql = "UPDATE employees SET full_name=?, role=?, department=?, email=?, phone=?, "
                + "assigned_greenhouse_id=?, shift_timing=?, hire_date=?, status=? WHERE employee_id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, emp.getFullName());
            ps.setString(2, emp.getRole());
            ps.setString(3, emp.getDepartment());
            ps.setString(4, emp.getEmail());
            ps.setString(5, emp.getPhone());
            if (emp.getAssignedGreenhouseId() == null) {
                ps.setNull(6, Types.INTEGER);
            } else {
                ps.setInt(6, emp.getAssignedGreenhouseId());
            }
            ps.setString(7, emp.getShiftTiming());
            ps.setDate(8, Date.valueOf(emp.getHireDate()));
            ps.setString(9, emp.getStatus());
            ps.setInt(10, emp.getId());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM employees WHERE employee_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private Employee mapRow(ResultSet rs) throws SQLException {
        Employee emp = new Employee();
        emp.setId(rs.getInt("employee_id"));
        emp.setFullName(rs.getString("full_name"));
        emp.setRole(rs.getString("role"));
        emp.setDepartment(rs.getString("department"));
        emp.setEmail(rs.getString("email"));
        emp.setPhone(rs.getString("phone"));
        int ghId = rs.getInt("assigned_greenhouse_id");
        emp.setAssignedGreenhouseId(rs.wasNull() ? null : ghId);
        emp.setAssignedGreenhouseName(rs.getString("greenhouse_name"));
        emp.setShiftTiming(rs.getString("shift_timing"));
        emp.setHireDate(rs.getDate("hire_date").toString());
        emp.setStatus(rs.getString("status"));
        return emp;
    }
}
