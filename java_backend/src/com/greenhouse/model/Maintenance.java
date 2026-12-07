package com.greenhouse.model;

import java.time.LocalDate;

/**
 * Maintenance entity demonstrating Inheritance (extends BaseEntity) and
 * Polymorphism (implements Schedulable alongside Plant).
 */
public class Maintenance extends BaseEntity implements Schedulable {
    private Integer greenhouseId;
    private String greenhouseName;
    private Integer employeeId;
    private String employeeName;
    private String taskTitle;
    private String taskType;
    private String priority;
    private String scheduledDate;
    private String completedDate;
    private String status;
    private double cost;
    private String notes;

    public Maintenance() {
        super();
        this.taskType = "Irrigation";
        this.priority = "Medium";
        this.scheduledDate = LocalDate.now().toString();
        this.status = "Pending";
        this.notes = "";
    }

    public Integer getGreenhouseId() {
        return greenhouseId;
    }

    public void setGreenhouseId(Integer greenhouseId) {
        this.greenhouseId = greenhouseId;
    }

    public String getGreenhouseName() {
        return greenhouseName;
    }

    public void setGreenhouseName(String greenhouseName) {
        this.greenhouseName = greenhouseName != null ? greenhouseName : "";
    }

    public Integer getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Integer employeeId) {
        this.employeeId = employeeId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public void setEmployeeName(String employeeName) {
        this.employeeName = employeeName != null ? employeeName : "";
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public void setTaskTitle(String taskTitle) {
        if (taskTitle == null || taskTitle.trim().isEmpty()) {
            throw new IllegalArgumentException("Maintenance task title is required.");
        }
        this.taskTitle = taskTitle.trim();
    }

    public String getTaskType() {
        return taskType;
    }

    public void setTaskType(String taskType) {
        this.taskType = taskType != null ? taskType.trim() : "Irrigation";
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority != null ? priority.trim() : "Medium";
    }

    public String getScheduledDate() {
        return scheduledDate;
    }

    public void setScheduledDate(String scheduledDate) {
        this.scheduledDate = scheduledDate;
    }

    public String getCompletedDate() {
        return completedDate;
    }

    public void setCompletedDate(String completedDate) {
        this.completedDate = completedDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status != null ? status.trim() : "Pending";
    }

    public double getCost() {
        return cost;
    }

    public void setCost(double cost) {
        if (cost < 0) {
            throw new IllegalArgumentException("Maintenance cost cannot be negative.");
        }
        this.cost = cost;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes != null ? notes : "";
    }

    @Override
    public String getNextActionDate() {
        return scheduledDate;
    }

    @Override
    public boolean isDueOrOverdue() {
        if ("Completed".equalsIgnoreCase(status) || "Cancelled".equalsIgnoreCase(status)) {
            return false;
        }
        if (scheduledDate == null || scheduledDate.isEmpty()) {
            return false;
        }
        return !LocalDate.parse(scheduledDate).isAfter(LocalDate.now());
    }

    @Override
    public String getSchedulePriority() {
        return priority;
    }

    @Override
    public String getEntityType() {
        return "Maintenance";
    }

    @Override
    public String getSummary() {
        return String.format("%s (%s) - Priority: %s, Status: %s", taskTitle, taskType, priority, status);
    }

    @Override
    public String toJson() {
        return "{"
                + "\"maintenance_id\":" + getId() + ","
                + "\"greenhouse_id\":" + (greenhouseId == null ? "null" : greenhouseId) + ","
                + "\"greenhouse_name\":\"" + escapeJson(greenhouseName) + "\","
                + "\"employee_id\":" + (employeeId == null ? "null" : employeeId) + ","
                + "\"employee_name\":\"" + escapeJson(employeeName) + "\","
                + "\"task_title\":\"" + escapeJson(taskTitle) + "\","
                + "\"task_type\":\"" + escapeJson(taskType) + "\","
                + "\"priority\":\"" + escapeJson(priority) + "\","
                + "\"scheduled_date\":\"" + escapeJson(scheduledDate) + "\","
                + "\"completed_date\":" + (completedDate == null || completedDate.isEmpty() ? "null" : "\"" + escapeJson(completedDate) + "\"") + ","
                + "\"status\":\"" + escapeJson(status) + "\","
                + "\"cost\":" + cost + ","
                + "\"notes\":\"" + escapeJson(notes) + "\""
                + "}";
    }
}
