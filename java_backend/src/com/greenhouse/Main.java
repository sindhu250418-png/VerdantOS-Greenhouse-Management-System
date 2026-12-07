package com.greenhouse;

import com.greenhouse.api.GreenhouseServer;
import com.greenhouse.db.DatabaseConnection;
import com.greenhouse.model.*;

import java.util.Arrays;
import java.util.List;

/**
 * Main entry point for the Greenhouse Management System Java Backend.
 * Supports:
 *   --verify-oop   Runs an OOP self-test verifying Encapsulation, Inheritance,
 *                  Polymorphism, and Abstraction without requiring MySQL.
 *   (default)      Starts the integrated HTTP API & static frontend server on port 8080.
 */
public class Main {
    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--verify-oop".equalsIgnoreCase(args[0])) {
            runOopVerification();
            return;
        }
        if (args.length > 0 && "--check-db".equalsIgnoreCase(args[0])) {
            System.out.println("Target JDBC URL : " + DatabaseConnection.getUrl());
            System.out.println("MySQL JDBC      : " + DatabaseConnection.checkStatus());
            return;
        }

        int port = 8080;
        String envPort = System.getenv("SERVER_PORT");
        if (envPort != null && !envPort.isEmpty()) {
            port = Integer.parseInt(envPort);
        }

        String frontendPath = "frontend";
        if (!new java.io.File(frontendPath).exists() && new java.io.File("../frontend").exists()) {
            frontendPath = "../frontend";
        }

        System.out.println("============================================================");
        System.out.println(" GREENHOUSE MANAGEMENT SYSTEM - Java OOP + JDBC Backend");
        System.out.println("============================================================");
        System.out.println("MySQL JDBC Status : " + DatabaseConnection.checkStatus());
        System.out.println("Target JDBC URL   : " + DatabaseConnection.getUrl());

        GreenhouseServer server = new GreenhouseServer(port, frontendPath);
        server.start();
    }

    /**
     * Verifies all OOP pillars using domain classes.
     */
    private static void runOopVerification() {
        System.out.println("=== Running Java OOP Verification ===");

        Greenhouse gh = new Greenhouse(1, "Emerald Canopy Dome", "North Wing", 2400, 26.5, 78.0, "Tropical", "Active");

        Plant plant = new Plant();
        plant.setId(1);
        plant.setCommonName("Monstera Deliciosa");
        plant.setScientificName("Monstera deliciosa");
        plant.setCategory("Tropical");
        plant.setGreenhouseId(gh.getId());
        plant.setHealthScore(95);
        plant.setWateringFrequencyDays(3);
        plant.setWaterAmountMl(450);

        Employee emp = new Employee();
        emp.setId(1);
        emp.setFullName("Dr. Ananya Sharma");
        emp.setRole("Botanist");
        emp.setDepartment("Plant Pathology");
        emp.setEmail("ananya@greenhouse.edu");
        emp.assignShift("Morning (07:00 - 15:00)", gh.getId());

        Inventory inv = new Inventory();
        inv.setId(1);
        inv.setSku("FERT-NPK-02");
        inv.setItemName("Organic NPK");
        inv.setCategory("Fertilizer");
        inv.setQuantity(8);
        inv.setReorderLevel(10);
        inv.setUnitCost(18.5);
        inv.adjustQuantity(5, true);

        Maintenance maint = new Maintenance();
        maint.setId(1);
        maint.setTaskTitle("Misting Nozzle Descaling");
        maint.setTaskType("Irrigation");
        maint.setPriority("High");
        maint.setCost(65.0);

        // Polymorphism via abstract BaseEntity
        List<BaseEntity> entities = Arrays.asList(gh, plant, emp, inv, maint);
        for (BaseEntity entity : entities) {
            System.out.println("[" + entity.getEntityType() + "] " + entity.getSummary());
        }

        // Polymorphism via Schedulable interface
        List<Schedulable> tasks = Arrays.asList(plant, maint);
        for (Schedulable task : tasks) {
            System.out.println("[Schedulable] Due=" + task.getNextActionDate()
                    + " | Priority=" + task.getSchedulePriority()
                    + " | ActionNeeded=" + task.isDueOrOverdue());
        }

        // Encapsulation check
        boolean caughtValidation = false;
        try {
            plant.setHealthScore(150);
        } catch (IllegalArgumentException expected) {
            caughtValidation = true;
        }
        if (!caughtValidation) {
            throw new AssertionError("Encapsulation validation failed for Plant.healthScore!");
        }
        System.out.println("Encapsulation validation passed.");
        System.out.println("=== All Java OOP Checks Passed ===");
    }
}
