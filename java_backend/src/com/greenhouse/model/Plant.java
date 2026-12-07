package com.greenhouse.model;

import java.time.LocalDate;

/**
 * Plant entity demonstrating Inheritance (extends BaseEntity),
 * Polymorphism (implements Schedulable), and Encapsulation.
 */
public class Plant extends BaseEntity implements Schedulable {
    private String commonName;
    private String scientificName;
    private String category;
    private Integer greenhouseId;
    private String greenhouseName;
    private String growthStage;
    private int healthScore;
    private int wateringFrequencyDays;
    private int waterAmountMl;
    private String lastWateredDate;
    private String nextWateringDate;
    private String plantedDate;
    private String notes;

    public Plant() {
        super();
        this.growthStage = "Seedling";
        this.healthScore = 90;
        this.wateringFrequencyDays = 2;
        this.waterAmountMl = 250;
        this.lastWateredDate = LocalDate.now().toString();
        this.nextWateringDate = LocalDate.now().plusDays(2).toString();
        this.plantedDate = LocalDate.now().toString();
        this.notes = "";
    }

    public String getCommonName() {
        return commonName;
    }

    public void setCommonName(String commonName) {
        if (commonName == null || commonName.trim().isEmpty()) {
            throw new IllegalArgumentException("Plant common name is required.");
        }
        this.commonName = commonName.trim();
    }

    public String getScientificName() {
        return scientificName;
    }

    public void setScientificName(String scientificName) {
        this.scientificName = scientificName != null ? scientificName.trim() : "";
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category != null ? category.trim() : "Herb";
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

    public String getGrowthStage() {
        return growthStage;
    }

    public void setGrowthStage(String growthStage) {
        this.growthStage = growthStage != null ? growthStage.trim() : "Seedling";
    }

    public int getHealthScore() {
        return healthScore;
    }

    public void setHealthScore(int healthScore) {
        if (healthScore < 0 || healthScore > 100) {
            throw new IllegalArgumentException("Health score must be between 0 and 100.");
        }
        this.healthScore = healthScore;
    }

    public int getWateringFrequencyDays() {
        return wateringFrequencyDays;
    }

    public void setWateringFrequencyDays(int wateringFrequencyDays) {
        if (wateringFrequencyDays < 1) {
            throw new IllegalArgumentException("Watering frequency must be at least 1 day.");
        }
        this.wateringFrequencyDays = wateringFrequencyDays;
    }

    public int getWaterAmountMl() {
        return waterAmountMl;
    }

    public void setWaterAmountMl(int waterAmountMl) {
        if (waterAmountMl <= 0) {
            throw new IllegalArgumentException("Water amount must be positive.");
        }
        this.waterAmountMl = waterAmountMl;
    }

    public String getLastWateredDate() {
        return lastWateredDate;
    }

    public void setLastWateredDate(String lastWateredDate) {
        this.lastWateredDate = lastWateredDate;
    }

    public String getNextWateringDate() {
        return nextWateringDate;
    }

    public void setNextWateringDate(String nextWateringDate) {
        this.nextWateringDate = nextWateringDate;
    }

    public String getPlantedDate() {
        return plantedDate;
    }

    public void setPlantedDate(String plantedDate) {
        this.plantedDate = plantedDate;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes != null ? notes : "";
    }

    /** Marks the plant as watered today and recalculates the next watering date. */
    public void recordWatering() {
        LocalDate today = LocalDate.now();
        this.lastWateredDate = today.toString();
        this.nextWateringDate = today.plusDays(this.wateringFrequencyDays).toString();
    }

    @Override
    public String getNextActionDate() {
        return nextWateringDate;
    }

    @Override
    public boolean isDueOrOverdue() {
        if (nextWateringDate == null || nextWateringDate.isEmpty()) {
            return false;
        }
        LocalDate due = LocalDate.parse(nextWateringDate);
        return !due.isAfter(LocalDate.now());
    }

    @Override
    public String getSchedulePriority() {
        if (nextWateringDate == null || nextWateringDate.isEmpty()) {
            return "Normal";
        }
        LocalDate due = LocalDate.parse(nextWateringDate);
        LocalDate today = LocalDate.now();
        if (due.isBefore(today)) {
            return "Overdue";
        }
        if (due.isEqual(today)) {
            return "Due Today";
        }
        return "Scheduled";
    }

    @Override
    public String getEntityType() {
        return "Plant";
    }

    @Override
    public String getSummary() {
        return String.format("%s (%s) - Health %d%%, Stage: %s, Next Water: %s",
                commonName, category, healthScore, growthStage, nextWateringDate);
    }

    @Override
    public String toJson() {
        return "{"
                + "\"plant_id\":" + getId() + ","
                + "\"common_name\":\"" + escapeJson(commonName) + "\","
                + "\"scientific_name\":\"" + escapeJson(scientificName) + "\","
                + "\"category\":\"" + escapeJson(category) + "\","
                + "\"greenhouse_id\":" + (greenhouseId == null ? "null" : greenhouseId) + ","
                + "\"greenhouse_name\":\"" + escapeJson(greenhouseName) + "\","
                + "\"growth_stage\":\"" + escapeJson(growthStage) + "\","
                + "\"health_score\":" + healthScore + ","
                + "\"watering_frequency_days\":" + wateringFrequencyDays + ","
                + "\"water_amount_ml\":" + waterAmountMl + ","
                + "\"last_watered_date\":\"" + escapeJson(lastWateredDate) + "\","
                + "\"next_watering_date\":\"" + escapeJson(nextWateringDate) + "\","
                + "\"planted_date\":\"" + escapeJson(plantedDate) + "\","
                + "\"priority\":\"" + escapeJson(getSchedulePriority()) + "\","
                + "\"notes\":\"" + escapeJson(notes) + "\""
                + "}";
    }
}
