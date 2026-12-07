package com.greenhouse.api;

import com.greenhouse.dao.*;
import com.greenhouse.db.DatabaseConnection;
import com.greenhouse.integration.PythonDsaClient;
import com.greenhouse.model.*;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.Executors;

/**
 * Integrated Java HTTP REST Server & Static Frontend Host.
 * Connects OOP Domain Models + JDBC MySQL DAOs + Python DSA Microservice.
 */
public class GreenhouseServer {
    private final int port;
    private final Path frontendDir;
    private final GreenhouseDAO greenhouseDAO = new GreenhouseDAO();
    private final PlantDAO plantDAO = new PlantDAO();
    private final EmployeeDAO employeeDAO = new EmployeeDAO();
    private final InventoryDAO inventoryDAO = new InventoryDAO();
    private final MaintenanceDAO maintenanceDAO = new MaintenanceDAO();
    private final PythonDsaClient dsaClient = new PythonDsaClient();
    private HttpServer server;

    public GreenhouseServer(int port, String frontendPath) {
        this.port = port;
        this.frontendDir = Paths.get(frontendPath).toAbsolutePath().normalize();
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/", new ApiRouter());
        server.createContext("/", new StaticFileHandler());
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("Java Greenhouse API & Web Server running at http://127.0.0.1:" + port);
        syncPythonOnStartup();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void syncPythonOnStartup() {
        try {
            List<Plant> plants = plantDAO.findAll();
            List<Inventory> inv = inventoryDAO.findAll();
            if (dsaClient.isAvailable()) {
                dsaClient.syncWithPython(plants, inv);
                System.out.println("[Integration] Synced " + plants.size() + " plants and "
                        + inv.size() + " inventory items to Python DSA Service.");
            } else {
                System.out.println("[Integration] Python DSA Service not detected at " + dsaClient.getBaseUrl()
                        + " yet. Sync will run automatically when requests arrive.");
            }
        } catch (Exception e) {
            System.out.println("[Startup Note] Initial MySQL -> Python sync skipped: " + e.getMessage());
        }
    }

    private void triggerAsyncPythonSync() {
        try {
            if (dsaClient.isAvailable()) {
                dsaClient.syncWithPython(plantDAO.findAll(), inventoryDAO.findAll());
            }
        } catch (Exception ignored) {
            // Non-blocking best-effort sync
        }
    }

    private class ApiRouter implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendResponse(exchange, 204, "application/json", "");
                return;
            }

            String method = exchange.getRequestMethod().toUpperCase();
            String rawPath = exchange.getRequestURI().getPath();
            String query = exchange.getRequestURI().getRawQuery();
            String path = rawPath.endsWith("/") && rawPath.length() > 1
                    ? rawPath.substring(0, rawPath.length() - 1)
                    : rawPath;

            try {
                if ("/api/health".equals(path) && "GET".equals(method)) {
                    handleHealth(exchange);
                } else if ("/api/dashboard".equals(path) && "GET".equals(method)) {
                    handleDashboard(exchange);
                } else if ("/api/reports".equals(path) && "GET".equals(method)) {
                    handleReports(exchange);
                } else if ("/api/watering/process-next".equals(path) && "POST".equals(method)) {
                    handleProcessNextWatering(exchange);
                } else if (path.startsWith("/api/dsa")) {
                    handleDsaProxy(exchange, method, rawPath, query);
                } else if (path.startsWith("/api/greenhouses")) {
                    handleGreenhouses(exchange, method, path);
                } else if (path.startsWith("/api/plants")) {
                    handlePlants(exchange, method, path);
                } else if (path.startsWith("/api/inventory")) {
                    handleInventory(exchange, method, path);
                } else if (path.startsWith("/api/employees")) {
                    handleEmployees(exchange, method, path);
                } else if (path.startsWith("/api/maintenance")) {
                    handleMaintenance(exchange, method, path);
                } else {
                    sendJson(exchange, 404, JsonUtil.errorJson("Endpoint not found: " + path));
                }
            } catch (SQLException sqlEx) {
                String msg = "MySQL JDBC Error: " + sqlEx.getMessage();
                sendJson(exchange, 503, "{\"error\":\"" + JsonUtil.escape(msg)
                        + "\",\"type\":\"JDBC_CONNECTION_ERROR\"}");
            } catch (IllegalArgumentException valEx) {
                sendJson(exchange, 400, JsonUtil.errorJson(valEx.getMessage()));
            } catch (Exception ex) {
                sendJson(exchange, 500, JsonUtil.errorJson("Server error: " + ex.getMessage()));
            }
        }
    }

    private void handleHealth(HttpExchange exchange) throws IOException {
        String mysqlStatus = DatabaseConnection.checkStatus();
        boolean dsaOnline = dsaClient.isAvailable();
        String json = "{"
                + "\"java_backend\":\"online\","
                + "\"mysql_jdbc\":\"" + JsonUtil.escape(mysqlStatus) + "\","
                + "\"mysql_connected\":" + "CONNECTED".equals(mysqlStatus) + ","
                + "\"python_dsa_online\":" + dsaOnline + ","
                + "\"python_dsa_url\":\"" + JsonUtil.escape(dsaClient.getBaseUrl()) + "\""
                + "}";
        sendJson(exchange, 200, json);
    }

    private void handleDashboard(HttpExchange exchange) throws SQLException, IOException {
        List<Greenhouse> greenhouses = greenhouseDAO.findAll();
        List<Plant> plants = plantDAO.findAll();
        List<Inventory> inventory = inventoryDAO.findAll();
        List<Employee> employees = employeeDAO.findAll();
        List<Maintenance> maintenance = maintenanceDAO.findAll();

        if (dsaClient.isAvailable()) {
            try {
                dsaClient.syncWithPython(plants, inventory);
            } catch (IOException ignored) {
            }
        }

        double avgHealth = plants.stream().mapToInt(Plant::getHealthScore).average().orElse(0.0);
        long lowStockCount = inventory.stream().filter(Inventory::isLowStock).count();
        double totalInventoryValue = inventory.stream().mapToDouble(Inventory::getTotalValue).sum();
        long activeEmployees = employees.stream().filter(e -> "Active".equalsIgnoreCase(e.getStatus())).count();
        long pendingMaint = maintenance.stream()
                .filter(m -> !"Completed".equalsIgnoreCase(m.getStatus()) && !"Cancelled".equalsIgnoreCase(m.getStatus()))
                .count();

        // Polymorphism demonstration: process Plant and Maintenance uniformly via Schedulable
        List<Schedulable> schedulables = new ArrayList<>();
        schedulables.addAll(plants);
        schedulables.addAll(maintenance);

        long dueWateringCount = plants.stream().filter(Plant::isDueOrOverdue).count();
        long dueSchedulablesCount = schedulables.stream().filter(Schedulable::isDueOrOverdue).count();

        StringBuilder alertsJson = new StringBuilder("[");
        int count = 0;
        for (Schedulable s : schedulables) {
            if (s.isDueOrOverdue()) {
                if (count > 0) alertsJson.append(",");
                BaseEntity entity = (BaseEntity) s;
                alertsJson.append("{")
                        .append("\"entity_type\":\"").append(JsonUtil.escape(entity.getEntityType())).append("\",")
                        .append("\"summary\":\"").append(JsonUtil.escape(entity.getSummary())).append("\",")
                        .append("\"due_date\":\"").append(JsonUtil.escape(s.getNextActionDate())).append("\",")
                        .append("\"priority\":\"").append(JsonUtil.escape(s.getSchedulePriority())).append("\"")
                        .append("}");
                count++;
            }
        }
        alertsJson.append("]");

        String json = "{"
                + "\"stats\":{"
                + "\"total_greenhouses\":" + greenhouses.size() + ","
                + "\"total_plants\":" + plants.size() + ","
                + "\"average_health_score\":" + (Math.round(avgHealth * 10.0) / 10.0) + ","
                + "\"due_watering_count\":" + dueWateringCount + ","
                + "\"total_inventory_items\":" + inventory.size() + ","
                + "\"low_stock_count\":" + lowStockCount + ","
                + "\"total_inventory_value\":" + (Math.round(totalInventoryValue * 100.0) / 100.0) + ","
                + "\"active_employees\":" + activeEmployees + ","
                + "\"total_employees\":" + employees.size() + ","
                + "\"pending_maintenance\":" + pendingMaint + ","
                + "\"due_schedulables_count\":" + dueSchedulablesCount
                + "},"
                + "\"greenhouses\":" + JsonUtil.toJsonArray(greenhouses) + ","
                + "\"schedulable_alerts\":" + alertsJson
                + "}";
        sendJson(exchange, 200, json);
    }

    private void handleReports(HttpExchange exchange) throws SQLException, IOException {
        List<Greenhouse> greenhouses = greenhouseDAO.findAll();
        List<Plant> plants = plantDAO.findAll();
        List<Inventory> inventory = inventoryDAO.findAll();
        List<Employee> employees = employeeDAO.findAll();
        List<Maintenance> maintenance = maintenanceDAO.findAll();

        Map<String, Integer> plantsByCategory = new LinkedHashMap<>();
        for (Plant p : plants) {
            plantsByCategory.merge(p.getCategory(), 1, Integer::sum);
        }

        List<Inventory> lowStock = new ArrayList<>();
        for (Inventory item : inventory) {
            if (item.isLowStock()) {
                lowStock.add(item);
            }
        }

        double totalMaintenanceCost = maintenance.stream().mapToDouble(Maintenance::getCost).sum();
        long completedMaint = maintenance.stream().filter(m -> "Completed".equalsIgnoreCase(m.getStatus())).count();

        StringBuilder catJson = new StringBuilder("{");
        int idx = 0;
        for (Map.Entry<String, Integer> entry : plantsByCategory.entrySet()) {
            if (idx++ > 0) catJson.append(",");
            catJson.append("\"").append(JsonUtil.escape(entry.getKey())).append("\":").append(entry.getValue());
        }
        catJson.append("}");

        StringBuilder ghBreakdown = new StringBuilder("[");
        for (int i = 0; i < greenhouses.size(); i++) {
            Greenhouse g = greenhouses.get(i);
            long plantCount = plants.stream()
                    .filter(p -> p.getGreenhouseId() != null && p.getGreenhouseId() == g.getId())
                    .count();
            double avgGhHealth = plants.stream()
                    .filter(p -> p.getGreenhouseId() != null && p.getGreenhouseId() == g.getId())
                    .mapToInt(Plant::getHealthScore)
                    .average().orElse(0.0);
            if (i > 0) ghBreakdown.append(",");
            ghBreakdown.append("{")
                    .append("\"greenhouse_id\":").append(g.getId()).append(",")
                    .append("\"name\":\"").append(JsonUtil.escape(g.getName())).append("\",")
                    .append("\"climate_type\":\"").append(JsonUtil.escape(g.getClimateType())).append("\",")
                    .append("\"temperature_c\":").append(g.getTemperatureC()).append(",")
                    .append("\"humidity_pct\":").append(g.getHumidityPct()).append(",")
                    .append("\"plant_count\":").append(plantCount).append(",")
                    .append("\"avg_health\":").append(Math.round(avgGhHealth * 10.0) / 10.0)
                    .append("}");
        }
        ghBreakdown.append("]");

        String json = "{"
                + "\"plants_by_category\":" + catJson + ","
                + "\"greenhouse_breakdown\":" + ghBreakdown + ","
                + "\"low_stock_items\":" + JsonUtil.toJsonArray(lowStock) + ","
                + "\"maintenance_summary\":{"
                + "\"total_tasks\":" + maintenance.size() + ","
                + "\"completed_tasks\":" + completedMaint + ","
                + "\"total_cost\":" + (Math.round(totalMaintenanceCost * 100.0) / 100.0)
                + "},"
                + "\"employee_count\":" + employees.size()
                + "}";
        sendJson(exchange, 200, json);
    }

    private void handleProcessNextWatering(HttpExchange exchange) throws IOException, SQLException {
        if (!dsaClient.isAvailable()) {
            sendJson(exchange, 503, JsonUtil.errorJson("Python DSA Service is offline. Start python_dsa/dsa_service.py on port 5001."));
            return;
        }
        PythonDsaClient.HttpResponse dsaRes = dsaClient.forward("POST", "/api/dsa/watering-queue/dequeue", "{\"actor\":\"Dashboard Operator\"}");
        Map<String, String> parsed = JsonUtil.parseObject(dsaRes.body);
        // Extract plant_id from nested task JSON if present
        String body = dsaRes.body;
        Integer wateredPlantId = extractNestedInt(body, "plant_id");
        if (wateredPlantId != null) {
            Optional<Plant> opt = plantDAO.findById(wateredPlantId);
            if (opt.isPresent()) {
                Plant plant = opt.get();
                plant.recordWatering();
                plantDAO.update(plant);
                triggerAsyncPythonSync();
            }
        }
        sendJson(exchange, dsaRes.statusCode, body);
    }

    private Integer extractNestedInt(String json, String key) {
        String token = "\"" + key + "\":";
        int idx = json.indexOf(token);
        if (idx < 0) return null;
        int start = idx + token.length();
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) start++;
        int end = start;
        while (end < json.length() && Character.isDigit(json.charAt(end))) end++;
        if (end > start) {
            return Integer.parseInt(json.substring(start, end));
        }
        return null;
    }

    private void handleDsaProxy(HttpExchange exchange, String method, String rawPath, String query) throws IOException {
        if (!dsaClient.isAvailable()) {
            sendJson(exchange, 503, JsonUtil.errorJson("Python DSA Service unavailable at " + dsaClient.getBaseUrl()));
            return;
        }
        String target = rawPath + (query != null && !query.isEmpty() ? "?" + query : "");
        String body = readBody(exchange);
        PythonDsaClient.HttpResponse res = dsaClient.forward(method, target, body);
        sendJson(exchange, res.statusCode, res.body);
    }

    // ---- GREENHOUSES CRUD ----
    private void handleGreenhouses(HttpExchange exchange, String method, String path) throws SQLException, IOException {
        Integer id = extractTrailingId(path, "/api/greenhouses");
        if ("GET".equals(method) && id == null) {
            sendJson(exchange, 200, JsonUtil.toJsonArray(greenhouseDAO.findAll()));
        } else if ("GET".equals(method) && id != null) {
            Optional<Greenhouse> gh = greenhouseDAO.findById(id);
            if (gh.isPresent()) sendJson(exchange, 200, gh.get().toJson());
            else sendJson(exchange, 404, JsonUtil.errorJson("Greenhouse not found"));
        } else if ("POST".equals(method)) {
            Map<String, String> data = JsonUtil.parseObject(readBody(exchange));
            Greenhouse gh = mapGreenhouse(data, new Greenhouse());
            Greenhouse created = greenhouseDAO.create(gh);
            dsaClient.pushActivity("CREATE_GREENHOUSE", "Java JDBC", "Added greenhouse: " + created.getName(), "API");
            sendJson(exchange, 201, created.toJson());
        } else if ("PUT".equals(method) && id != null) {
            Map<String, String> data = JsonUtil.parseObject(readBody(exchange));
            Greenhouse existing = greenhouseDAO.findById(id).orElseThrow(() -> new IllegalArgumentException("Greenhouse ID not found: " + id));
            mapGreenhouse(data, existing);
            greenhouseDAO.update(existing);
            dsaClient.pushActivity("UPDATE_GREENHOUSE", "Java JDBC", "Updated greenhouse #" + id, "API");
            sendJson(exchange, 200, existing.toJson());
        } else if ("DELETE".equals(method) && id != null) {
            boolean deleted = greenhouseDAO.delete(id);
            if (deleted) {
                dsaClient.pushActivity("DELETE_GREENHOUSE", "Java JDBC", "Deleted greenhouse #" + id, "API");
                sendJson(exchange, 200, "{\"deleted\":true,\"id\":" + id + "}");
            } else {
                sendJson(exchange, 404, JsonUtil.errorJson("Greenhouse not found"));
            }
        } else {
            sendJson(exchange, 405, JsonUtil.errorJson("Method not allowed"));
        }
    }

    // ---- PLANTS CRUD + WATERING ----
    private void handlePlants(HttpExchange exchange, String method, String path) throws SQLException, IOException {
        if (path.matches("/api/plants/\\d+/water") && "POST".equals(method)) {
            int id = Integer.parseInt(path.split("/")[3]);
            Plant plant = plantDAO.findById(id).orElseThrow(() -> new IllegalArgumentException("Plant not found: " + id));
            plant.recordWatering();
            plantDAO.update(plant);
            triggerAsyncPythonSync();
            dsaClient.pushActivity("WATER_PLANT", "Java JDBC", "Watered plant: " + plant.getCommonName(), "Operator");
            sendJson(exchange, 200, plant.toJson());
            return;
        }

        Integer id = extractTrailingId(path, "/api/plants");
        if ("GET".equals(method) && id == null) {
            sendJson(exchange, 200, JsonUtil.toJsonArray(plantDAO.findAll()));
        } else if ("GET".equals(method) && id != null) {
            Optional<Plant> p = plantDAO.findById(id);
            if (p.isPresent()) sendJson(exchange, 200, p.get().toJson());
            else sendJson(exchange, 404, JsonUtil.errorJson("Plant not found"));
        } else if ("POST".equals(method)) {
            Map<String, String> data = JsonUtil.parseObject(readBody(exchange));
            Plant plant = mapPlant(data, new Plant());
            Plant created = plantDAO.create(plant);
            triggerAsyncPythonSync();
            dsaClient.pushActivity("CREATE_PLANT", "Plant Management", "Added plant: " + created.getCommonName(), "Operator");
            sendJson(exchange, 201, plantDAO.findById(created.getId()).orElse(created).toJson());
        } else if ("PUT".equals(method) && id != null) {
            Map<String, String> data = JsonUtil.parseObject(readBody(exchange));
            Plant existing = plantDAO.findById(id).orElseThrow(() -> new IllegalArgumentException("Plant ID not found: " + id));
            mapPlant(data, existing);
            plantDAO.update(existing);
            triggerAsyncPythonSync();
            dsaClient.pushActivity("UPDATE_PLANT", "Plant Management", "Updated plant: " + existing.getCommonName(), "Operator");
            sendJson(exchange, 200, plantDAO.findById(id).orElse(existing).toJson());
        } else if ("DELETE".equals(method) && id != null) {
            boolean deleted = plantDAO.delete(id);
            if (deleted) {
                triggerAsyncPythonSync();
                dsaClient.pushActivity("DELETE_PLANT", "Plant Management", "Removed plant #" + id, "Operator");
                sendJson(exchange, 200, "{\"deleted\":true,\"id\":" + id + "}");
            } else {
                sendJson(exchange, 404, JsonUtil.errorJson("Plant not found"));
            }
        } else {
            sendJson(exchange, 405, JsonUtil.errorJson("Method not allowed"));
        }
    }

    // ---- INVENTORY CRUD ----
    private void handleInventory(HttpExchange exchange, String method, String path) throws SQLException, IOException {
        Integer id = extractTrailingId(path, "/api/inventory");
        if ("GET".equals(method) && id == null) {
            sendJson(exchange, 200, JsonUtil.toJsonArray(inventoryDAO.findAll()));
        } else if ("GET".equals(method) && id != null) {
            Optional<Inventory> item = inventoryDAO.findById(id);
            if (item.isPresent()) sendJson(exchange, 200, item.get().toJson());
            else sendJson(exchange, 404, JsonUtil.errorJson("Inventory item not found"));
        } else if ("POST".equals(method)) {
            Map<String, String> data = JsonUtil.parseObject(readBody(exchange));
            Inventory item = mapInventory(data, new Inventory());
            Inventory created = inventoryDAO.create(item);
            triggerAsyncPythonSync();
            dsaClient.pushActivity("CREATE_INVENTORY", "Inventory", "Added SKU " + created.getSku() + " (" + created.getItemName() + ")", "Operator");
            sendJson(exchange, 201, inventoryDAO.findById(created.getId()).orElse(created).toJson());
        } else if ("PUT".equals(method) && id != null) {
            Map<String, String> data = JsonUtil.parseObject(readBody(exchange));
            Inventory existing = inventoryDAO.findById(id).orElseThrow(() -> new IllegalArgumentException("Inventory ID not found: " + id));
            mapInventory(data, existing);
            inventoryDAO.update(existing);
            triggerAsyncPythonSync();
            dsaClient.pushActivity("UPDATE_INVENTORY", "Inventory", "Updated SKU " + existing.getSku(), "Operator");
            sendJson(exchange, 200, inventoryDAO.findById(id).orElse(existing).toJson());
        } else if ("DELETE".equals(method) && id != null) {
            boolean deleted = inventoryDAO.delete(id);
            if (deleted) {
                triggerAsyncPythonSync();
                dsaClient.pushActivity("DELETE_INVENTORY", "Inventory", "Deleted inventory #" + id, "Operator");
                sendJson(exchange, 200, "{\"deleted\":true,\"id\":" + id + "}");
            } else {
                sendJson(exchange, 404, JsonUtil.errorJson("Inventory item not found"));
            }
        } else {
            sendJson(exchange, 405, JsonUtil.errorJson("Method not allowed"));
        }
    }

    // ---- EMPLOYEES CRUD ----
    private void handleEmployees(HttpExchange exchange, String method, String path) throws SQLException, IOException {
        Integer id = extractTrailingId(path, "/api/employees");
        if ("GET".equals(method) && id == null) {
            sendJson(exchange, 200, JsonUtil.toJsonArray(employeeDAO.findAll()));
        } else if ("GET".equals(method) && id != null) {
            Optional<Employee> emp = employeeDAO.findById(id);
            if (emp.isPresent()) sendJson(exchange, 200, emp.get().toJson());
            else sendJson(exchange, 404, JsonUtil.errorJson("Employee not found"));
        } else if ("POST".equals(method)) {
            Map<String, String> data = JsonUtil.parseObject(readBody(exchange));
            Employee emp = mapEmployee(data, new Employee());
            Employee created = employeeDAO.create(emp);
            dsaClient.pushActivity("CREATE_EMPLOYEE", "HR & Staff", "Hired " + created.getFullName() + " (" + created.getRole() + ")", "Admin");
            sendJson(exchange, 201, employeeDAO.findById(created.getId()).orElse(created).toJson());
        } else if ("PUT".equals(method) && id != null) {
            Map<String, String> data = JsonUtil.parseObject(readBody(exchange));
            Employee existing = employeeDAO.findById(id).orElseThrow(() -> new IllegalArgumentException("Employee ID not found: " + id));
            mapEmployee(data, existing);
            employeeDAO.update(existing);
            dsaClient.pushActivity("UPDATE_EMPLOYEE", "HR & Staff", "Updated employee #" + id, "Admin");
            sendJson(exchange, 200, employeeDAO.findById(id).orElse(existing).toJson());
        } else if ("DELETE".equals(method) && id != null) {
            boolean deleted = employeeDAO.delete(id);
            if (deleted) {
                dsaClient.pushActivity("DELETE_EMPLOYEE", "HR & Staff", "Removed employee #" + id, "Admin");
                sendJson(exchange, 200, "{\"deleted\":true,\"id\":" + id + "}");
            } else {
                sendJson(exchange, 404, JsonUtil.errorJson("Employee not found"));
            }
        } else {
            sendJson(exchange, 405, JsonUtil.errorJson("Method not allowed"));
        }
    }

    // ---- MAINTENANCE CRUD ----
    private void handleMaintenance(HttpExchange exchange, String method, String path) throws SQLException, IOException {
        Integer id = extractTrailingId(path, "/api/maintenance");
        if ("GET".equals(method) && id == null) {
            sendJson(exchange, 200, JsonUtil.toJsonArray(maintenanceDAO.findAll()));
        } else if ("GET".equals(method) && id != null) {
            Optional<Maintenance> m = maintenanceDAO.findById(id);
            if (m.isPresent()) sendJson(exchange, 200, m.get().toJson());
            else sendJson(exchange, 404, JsonUtil.errorJson("Maintenance record not found"));
        } else if ("POST".equals(method)) {
            Map<String, String> data = JsonUtil.parseObject(readBody(exchange));
            Maintenance m = mapMaintenance(data, new Maintenance());
            Maintenance created = maintenanceDAO.create(m);
            dsaClient.pushActivity("CREATE_MAINTENANCE", "Maintenance", "Scheduled: " + created.getTaskTitle(), "Supervisor");
            sendJson(exchange, 201, maintenanceDAO.findById(created.getId()).orElse(created).toJson());
        } else if ("PUT".equals(method) && id != null) {
            Map<String, String> data = JsonUtil.parseObject(readBody(exchange));
            Maintenance existing = maintenanceDAO.findById(id).orElseThrow(() -> new IllegalArgumentException("Maintenance ID not found: " + id));
            mapMaintenance(data, existing);
            maintenanceDAO.update(existing);
            dsaClient.pushActivity("UPDATE_MAINTENANCE", "Maintenance", "Updated task #" + id + " -> " + existing.getStatus(), "Supervisor");
            sendJson(exchange, 200, maintenanceDAO.findById(id).orElse(existing).toJson());
        } else if ("DELETE".equals(method) && id != null) {
            boolean deleted = maintenanceDAO.delete(id);
            if (deleted) {
                dsaClient.pushActivity("DELETE_MAINTENANCE", "Maintenance", "Deleted maintenance #" + id, "Supervisor");
                sendJson(exchange, 200, "{\"deleted\":true,\"id\":" + id + "}");
            } else {
                sendJson(exchange, 404, JsonUtil.errorJson("Maintenance record not found"));
            }
        } else {
            sendJson(exchange, 405, JsonUtil.errorJson("Method not allowed"));
        }
    }

    // ---- Mappers ----
    private Greenhouse mapGreenhouse(Map<String, String> d, Greenhouse gh) {
        if (d.containsKey("name")) gh.setName(d.get("name"));
        if (d.containsKey("location")) gh.setLocation(d.get("location"));
        if (d.containsKey("area_sqft")) gh.setAreaSqft(Double.parseDouble(d.get("area_sqft")));
        if (d.containsKey("temperature_c")) gh.setTemperatureC(Double.parseDouble(d.get("temperature_c")));
        if (d.containsKey("humidity_pct")) gh.setHumidityPct(Double.parseDouble(d.get("humidity_pct")));
        if (d.containsKey("climate_type")) gh.setClimateType(d.get("climate_type"));
        if (d.containsKey("status")) gh.setStatus(d.get("status"));
        return gh;
    }

    private Plant mapPlant(Map<String, String> d, Plant p) {
        if (d.containsKey("common_name")) p.setCommonName(d.get("common_name"));
        if (d.containsKey("scientific_name")) p.setScientificName(d.get("scientific_name"));
        if (d.containsKey("category")) p.setCategory(d.get("category"));
        if (d.containsKey("greenhouse_id")) p.setGreenhouseId(parseNullableInt(d.get("greenhouse_id")));
        if (d.containsKey("growth_stage")) p.setGrowthStage(d.get("growth_stage"));
        if (d.containsKey("health_score")) p.setHealthScore(Integer.parseInt(d.get("health_score")));
        if (d.containsKey("watering_frequency_days")) p.setWateringFrequencyDays(Integer.parseInt(d.get("watering_frequency_days")));
        if (d.containsKey("water_amount_ml")) p.setWaterAmountMl(Integer.parseInt(d.get("water_amount_ml")));
        if (d.containsKey("last_watered_date") && isPresent(d.get("last_watered_date"))) p.setLastWateredDate(d.get("last_watered_date"));
        if (d.containsKey("next_watering_date") && isPresent(d.get("next_watering_date"))) {
            p.setNextWateringDate(d.get("next_watering_date"));
        } else if (p.getId() == 0 && d.containsKey("watering_frequency_days")) {
            p.setNextWateringDate(LocalDate.parse(p.getLastWateredDate()).plusDays(p.getWateringFrequencyDays()).toString());
        }
        if (d.containsKey("planted_date") && isPresent(d.get("planted_date"))) p.setPlantedDate(d.get("planted_date"));
        if (d.containsKey("notes")) p.setNotes(d.get("notes"));
        return p;
    }

    private Inventory mapInventory(Map<String, String> d, Inventory item) {
        if (d.containsKey("sku")) item.setSku(d.get("sku"));
        if (d.containsKey("item_name")) item.setItemName(d.get("item_name"));
        if (d.containsKey("category")) item.setCategory(d.get("category"));
        if (d.containsKey("quantity")) item.setQuantity(Integer.parseInt(d.get("quantity")));
        if (d.containsKey("unit")) item.setUnit(d.get("unit"));
        if (d.containsKey("reorder_level")) item.setReorderLevel(Integer.parseInt(d.get("reorder_level")));
        if (d.containsKey("unit_cost")) item.setUnitCost(Double.parseDouble(d.get("unit_cost")));
        if (d.containsKey("supplier")) item.setSupplier(d.get("supplier"));
        if (d.containsKey("greenhouse_id")) item.setGreenhouseId(parseNullableInt(d.get("greenhouse_id")));
        if (d.containsKey("last_restocked") && isPresent(d.get("last_restocked"))) item.setLastRestocked(d.get("last_restocked"));
        return item;
    }

    private Employee mapEmployee(Map<String, String> d, Employee emp) {
        if (d.containsKey("full_name")) emp.setFullName(d.get("full_name"));
        if (d.containsKey("role")) emp.setRole(d.get("role"));
        if (d.containsKey("department")) emp.setDepartment(d.get("department"));
        if (d.containsKey("email")) emp.setEmail(d.get("email"));
        if (d.containsKey("phone")) emp.setPhone(d.get("phone"));
        if (d.containsKey("assigned_greenhouse_id")) emp.setAssignedGreenhouseId(parseNullableInt(d.get("assigned_greenhouse_id")));
        if (d.containsKey("shift_timing")) emp.setShiftTiming(d.get("shift_timing"));
        if (d.containsKey("hire_date") && isPresent(d.get("hire_date"))) emp.setHireDate(d.get("hire_date"));
        if (d.containsKey("status")) emp.setStatus(d.get("status"));
        return emp;
    }

    private Maintenance mapMaintenance(Map<String, String> d, Maintenance m) {
        if (d.containsKey("greenhouse_id")) m.setGreenhouseId(parseNullableInt(d.get("greenhouse_id")));
        if (d.containsKey("employee_id")) m.setEmployeeId(parseNullableInt(d.get("employee_id")));
        if (d.containsKey("task_title")) m.setTaskTitle(d.get("task_title"));
        if (d.containsKey("task_type")) m.setTaskType(d.get("task_type"));
        if (d.containsKey("priority")) m.setPriority(d.get("priority"));
        if (d.containsKey("scheduled_date") && isPresent(d.get("scheduled_date"))) m.setScheduledDate(d.get("scheduled_date"));
        if (d.containsKey("completed_date")) m.setCompletedDate(isPresent(d.get("completed_date")) ? d.get("completed_date") : null);
        if (d.containsKey("status")) {
            m.setStatus(d.get("status"));
            if ("Completed".equalsIgnoreCase(m.getStatus()) && (m.getCompletedDate() == null || m.getCompletedDate().isEmpty())) {
                m.setCompletedDate(LocalDate.now().toString());
            }
        }
        if (d.containsKey("cost")) m.setCost(Double.parseDouble(d.get("cost")));
        if (d.containsKey("notes")) m.setNotes(d.get("notes"));
        return m;
    }

    private static boolean isPresent(String val) {
        return val != null && !val.trim().isEmpty() && !"null".equalsIgnoreCase(val.trim());
    }

    private static Integer parseNullableInt(String val) {
        if (!isPresent(val)) return null;
        return Integer.parseInt(val.trim());
    }

    private static Integer extractTrailingId(String path, String prefix) {
        if (path.equals(prefix)) return null;
        if (path.startsWith(prefix + "/")) {
            String sub = path.substring(prefix.length() + 1);
            if (!sub.contains("/")) {
                return Integer.parseInt(sub);
            }
        }
        return null;
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int r;
            while ((r = is.read(buf)) != -1) {
                out.write(buf, 0, r);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        sendResponse(exchange, status, "application/json; charset=utf-8", json);
    }

    private static void sendResponse(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    private class StaticFileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String uriPath = exchange.getRequestURI().getPath();
            if ("/".equals(uriPath)) {
                uriPath = "/index.html";
            }
            Path requested = frontendDir.resolve(uriPath.substring(1)).normalize();
            if (!requested.startsWith(frontendDir) || !Files.exists(requested) || Files.isDirectory(requested)) {
                String notFound = "<h1>404 - File Not Found</h1>";
                sendResponse(exchange, 404, "text/html; charset=utf-8", notFound);
                return;
            }
            byte[] data = Files.readAllBytes(requested);
            String mime = detectMimeType(requested.toString());
            exchange.getResponseHeaders().set("Content-Type", mime);
            exchange.sendResponseHeaders(200, data.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(data);
            }
        }

        private String detectMimeType(String path) {
            if (path.endsWith(".html")) return "text/html; charset=utf-8";
            if (path.endsWith(".css")) return "text/css; charset=utf-8";
            if (path.endsWith(".js")) return "application/javascript; charset=utf-8";
            if (path.endsWith(".json")) return "application/json; charset=utf-8";
            if (path.endsWith(".svg")) return "image/svg+xml";
            if (path.endsWith(".png")) return "image/png";
            return "application/octet-stream";
        }
    }
}
