package com.greenhouse.model;

import java.time.LocalDate;

/**
 * Inventory entity demonstrating Inheritance, Encapsulation, and Domain Validation.
 */
public class Inventory extends BaseEntity {
    private String sku;
    private String itemName;
    private String category;
    private int quantity;
    private String unit;
    private int reorderLevel;
    private double unitCost;
    private String supplier;
    private Integer greenhouseId;
    private String greenhouseName;
    private String lastRestocked;

    public Inventory() {
        super();
        this.unit = "units";
        this.reorderLevel = 10;
        this.lastRestocked = LocalDate.now().toString();
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        if (sku == null || sku.trim().isEmpty()) {
            throw new IllegalArgumentException("SKU cannot be empty.");
        }
        this.sku = sku.trim().toUpperCase();
    }

    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        if (itemName == null || itemName.trim().isEmpty()) {
            throw new IllegalArgumentException("Item name cannot be empty.");
        }
        this.itemName = itemName.trim();
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category != null ? category.trim() : "Tools";
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("Inventory quantity cannot be negative.");
        }
        this.quantity = quantity;
    }

    /** Overloaded stock adjustment method. */
    public void adjustQuantity(int delta) {
        int next = this.quantity + delta;
        if (next < 0) {
            throw new IllegalArgumentException("Insufficient inventory stock.");
        }
        this.quantity = next;
    }

    /** Overloaded stock adjustment updating restock date on positive additions. */
    public void adjustQuantity(int delta, boolean updateRestockDate) {
        adjustQuantity(delta);
        if (delta > 0 && updateRestockDate) {
            this.lastRestocked = LocalDate.now().toString();
        }
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit != null ? unit.trim() : "units";
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    public void setReorderLevel(int reorderLevel) {
        if (reorderLevel < 0) {
            throw new IllegalArgumentException("Reorder level cannot be negative.");
        }
        this.reorderLevel = reorderLevel;
    }

    public double getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(double unitCost) {
        if (unitCost < 0) {
            throw new IllegalArgumentException("Unit cost cannot be negative.");
        }
        this.unitCost = unitCost;
    }

    public String getSupplier() {
        return supplier;
    }

    public void setSupplier(String supplier) {
        this.supplier = supplier != null ? supplier.trim() : "";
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

    public String getLastRestocked() {
        return lastRestocked;
    }

    public void setLastRestocked(String lastRestocked) {
        this.lastRestocked = lastRestocked;
    }

    public boolean isLowStock() {
        return quantity <= reorderLevel;
    }

    public double getTotalValue() {
        return Math.round(quantity * unitCost * 100.0) / 100.0;
    }

    @Override
    public String getEntityType() {
        return "Inventory";
    }

    @Override
    public String getSummary() {
        return String.format("[%s] %s: %d %s (Low stock: %s)", sku, itemName, quantity, unit, isLowStock() ? "YES" : "NO");
    }

    @Override
    public String toJson() {
        return "{"
                + "\"item_id\":" + getId() + ","
                + "\"sku\":\"" + escapeJson(sku) + "\","
                + "\"item_name\":\"" + escapeJson(itemName) + "\","
                + "\"category\":\"" + escapeJson(category) + "\","
                + "\"quantity\":" + quantity + ","
                + "\"unit\":\"" + escapeJson(unit) + "\","
                + "\"reorder_level\":" + reorderLevel + ","
                + "\"unit_cost\":" + unitCost + ","
                + "\"total_value\":" + getTotalValue() + ","
                + "\"low_stock\":" + isLowStock() + ","
                + "\"supplier\":\"" + escapeJson(supplier) + "\","
                + "\"greenhouse_id\":" + (greenhouseId == null ? "null" : greenhouseId) + ","
                + "\"greenhouse_name\":\"" + escapeJson(greenhouseName) + "\","
                + "\"last_restocked\":\"" + escapeJson(lastRestocked) + "\""
                + "}";
    }
}
