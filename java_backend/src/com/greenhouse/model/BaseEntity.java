package com.greenhouse.model;

/**
 * Abstract base class demonstrating Abstraction and Encapsulation.
 * All domain entities (Plant, Greenhouse, Employee, Inventory, Maintenance)
 * inherit common identity management and must implement polymorphic summary
 * and JSON serialization behavior.
 */
public abstract class BaseEntity {
    private int id;

    protected BaseEntity() {
    }

    protected BaseEntity(int id) {
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        if (id < 0) {
            throw new IllegalArgumentException("Entity ID cannot be negative.");
        }
        this.id = id;
    }

    /** Polymorphic entity type identifier. */
    public abstract String getEntityType();

    /** Polymorphic human-readable one-line summary. */
    public abstract String getSummary();

    /** Polymorphic JSON representation for REST API & Python integration. */
    public abstract String toJson();

    protected static String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
