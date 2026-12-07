package com.greenhouse.model;

import java.time.LocalDate;

/**
 * Employee entity demonstrating Inheritance, Encapsulation, and Method Overloading.
 */
public class Employee extends BaseEntity {
    private String fullName;
    private String role;
    private String department;
    private String email;
    private String phone;
    private Integer assignedGreenhouseId;
    private String assignedGreenhouseName;
    private String shiftTiming;
    private String hireDate;
    private String status;

    public Employee() {
        super();
        this.role = "Caretaker";
        this.shiftTiming = "Morning (07:00 - 15:00)";
        this.hireDate = LocalDate.now().toString();
        this.status = "Active";
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new IllegalArgumentException("Employee full name is required.");
        }
        this.fullName = fullName.trim();
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role != null ? role.trim() : "Caretaker";
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department != null ? department.trim() : "Operations";
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        if (email == null || !email.contains("@")) {
            throw new IllegalArgumentException("Valid employee email is required.");
        }
        this.email = email.trim();
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone != null ? phone.trim() : "";
    }

    public Integer getAssignedGreenhouseId() {
        return assignedGreenhouseId;
    }

    public void setAssignedGreenhouseId(Integer assignedGreenhouseId) {
        this.assignedGreenhouseId = assignedGreenhouseId;
    }

    public String getAssignedGreenhouseName() {
        return assignedGreenhouseName;
    }

    public void setAssignedGreenhouseName(String assignedGreenhouseName) {
        this.assignedGreenhouseName = assignedGreenhouseName != null ? assignedGreenhouseName : "";
    }

    public String getShiftTiming() {
        return shiftTiming;
    }

    public void setShiftTiming(String shiftTiming) {
        this.shiftTiming = shiftTiming != null ? shiftTiming.trim() : "Morning (07:00 - 15:00)";
    }

    /** Overloaded convenience method demonstrating compile-time polymorphism. */
    public void assignShift(String shiftTiming) {
        setShiftTiming(shiftTiming);
    }

    /** Overloaded assignment updating both shift and assigned greenhouse. */
    public void assignShift(String shiftTiming, Integer greenhouseId) {
        setShiftTiming(shiftTiming);
        setAssignedGreenhouseId(greenhouseId);
    }

    public String getHireDate() {
        return hireDate;
    }

    public void setHireDate(String hireDate) {
        this.hireDate = hireDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status != null ? status.trim() : "Active";
    }

    @Override
    public String getEntityType() {
        return "Employee";
    }

    @Override
    public String getSummary() {
        return String.format("%s - %s (%s) [%s]", fullName, role, department, status);
    }

    @Override
    public String toJson() {
        return "{"
                + "\"employee_id\":" + getId() + ","
                + "\"full_name\":\"" + escapeJson(fullName) + "\","
                + "\"role\":\"" + escapeJson(role) + "\","
                + "\"department\":\"" + escapeJson(department) + "\","
                + "\"email\":\"" + escapeJson(email) + "\","
                + "\"phone\":\"" + escapeJson(phone) + "\","
                + "\"assigned_greenhouse_id\":" + (assignedGreenhouseId == null ? "null" : assignedGreenhouseId) + ","
                + "\"assigned_greenhouse_name\":\"" + escapeJson(assignedGreenhouseName) + "\","
                + "\"shift_timing\":\"" + escapeJson(shiftTiming) + "\","
                + "\"hire_date\":\"" + escapeJson(hireDate) + "\","
                + "\"status\":\"" + escapeJson(status) + "\""
                + "}";
    }
}
