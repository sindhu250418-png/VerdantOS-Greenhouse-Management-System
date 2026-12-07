package com.greenhouse.model;

import java.time.LocalDate;

/**
 * Greenhouse entity demonstrating Inheritance and Encapsulation.
 */
public class Greenhouse extends BaseEntity {
    private String name;
    private String location;
    private double areaSqft;
    private double temperatureC;
    private double humidityPct;
    private String climateType;
    private String status;

    public Greenhouse() {
        super();
        this.temperatureC = 24.0;
        this.humidityPct = 65.0;
        this.climateType = "Temperate";
        this.status = "Active";
    }

    public Greenhouse(int id, String name, String location, double areaSqft,
                      double temperatureC, double humidityPct, String climateType, String status) {
        super(id);
        setName(name);
        setLocation(location);
        setAreaSqft(areaSqft);
        setTemperatureC(temperatureC);
        setHumidityPct(humidityPct);
        setClimateType(climateType);
        setStatus(status);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Greenhouse name cannot be empty.");
        }
        this.name = name.trim();
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location != null ? location.trim() : "";
    }

    public double getAreaSqft() {
        return areaSqft;
    }

    public void setAreaSqft(double areaSqft) {
        if (areaSqft <= 0) {
            throw new IllegalArgumentException("Area must be positive.");
        }
        this.areaSqft = areaSqft;
    }

    public double getTemperatureC() {
        return temperatureC;
    }

    public void setTemperatureC(double temperatureC) {
        if (temperatureC < -10 || temperatureC > 60) {
            throw new IllegalArgumentException("Temperature out of greenhouse operating range (-10 to 60 C).");
        }
        this.temperatureC = temperatureC;
    }

    public double getHumidityPct() {
        return humidityPct;
    }

    public void setHumidityPct(double humidityPct) {
        if (humidityPct < 0 || humidityPct > 100) {
            throw new IllegalArgumentException("Humidity must be between 0 and 100%.");
        }
        this.humidityPct = humidityPct;
    }

    public String getClimateType() {
        return climateType;
    }

    public void setClimateType(String climateType) {
        this.climateType = climateType != null ? climateType.trim() : "Temperate";
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status != null ? status.trim() : "Active";
    }

    @Override
    public String getEntityType() {
        return "Greenhouse";
    }

    @Override
    public String getSummary() {
        return String.format("%s (%s) - %.1f C, %.1f%% RH [%s]", name, climateType, temperatureC, humidityPct, status);
    }

    @Override
    public String toJson() {
        return "{"
                + "\"greenhouse_id\":" + getId() + ","
                + "\"name\":\"" + escapeJson(name) + "\","
                + "\"location\":\"" + escapeJson(location) + "\","
                + "\"area_sqft\":" + areaSqft + ","
                + "\"temperature_c\":" + temperatureC + ","
                + "\"humidity_pct\":" + humidityPct + ","
                + "\"climate_type\":\"" + escapeJson(climateType) + "\","
                + "\"status\":\"" + escapeJson(status) + "\""
                + "}";
    }
}
