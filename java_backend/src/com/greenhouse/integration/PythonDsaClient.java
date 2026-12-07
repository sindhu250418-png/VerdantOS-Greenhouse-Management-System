package com.greenhouse.integration;

import com.greenhouse.api.JsonUtil;
import com.greenhouse.model.Inventory;
import com.greenhouse.model.Plant;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Integration client connecting the Java OOP/JDBC backend with the
 * Python DSA Microservice (http://127.0.0.1:5001).
 */
public class PythonDsaClient {
    private final String baseUrl;

    public PythonDsaClient() {
        String envUrl = System.getenv("PYTHON_DSA_URL");
        this.baseUrl = (envUrl != null && !envUrl.isEmpty()) ? envUrl : "http://127.0.0.1:5001";
    }

    public PythonDsaClient(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    /**
     * Checks whether the Python DSA HTTP service is online.
     */
    public boolean isAvailable() {
        try {
            HttpResponse res = request("GET", "/api/dsa/health", null);
            return res.statusCode == 200;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Pushes live MySQL Plants & Inventory lists to Python DSA structures.
     */
    public String syncWithPython(List<Plant> plants, List<Inventory> inventory) throws IOException {
        String payload = "{"
                + "\"source\":\"Java JDBC Backend\","
                + "\"plants\":" + JsonUtil.toJsonArray(plants) + ","
                + "\"inventory\":" + JsonUtil.toJsonArray(inventory)
                + "}";
        HttpResponse res = request("POST", "/api/dsa/sync", payload);
        return res.body;
    }

    /**
     * Pushes an audit event onto the Python ActivityStack (LIFO).
     */
    public void pushActivity(String action, String category, String details, String actor) {
        String payload = "{"
                + "\"action\":\"" + JsonUtil.escape(action) + "\","
                + "\"category\":\"" + JsonUtil.escape(category) + "\","
                + "\"details\":\"" + JsonUtil.escape(details) + "\","
                + "\"actor\":\"" + JsonUtil.escape(actor) + "\""
                + "}";
        try {
            request("POST", "/api/dsa/activity-stack/push", payload);
        } catch (IOException ignored) {
            // Non-fatal if Python DSA service is temporarily offline
        }
    }

    /**
     * Generic forwarder used by Java API gateway to proxy /api/dsa/* requests.
     */
    public HttpResponse forward(String method, String pathAndQuery, String body) throws IOException {
        return request(method, pathAndQuery, body);
    }

    private HttpResponse request(String method, String pathAndQuery, String jsonBody) throws IOException {
        URL url = new URL(baseUrl + pathAndQuery);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(2500);
        conn.setReadTimeout(4000);
        conn.setRequestProperty("Accept", "application/json");

        if (jsonBody != null && ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method))) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }
        }

        int code = conn.getResponseCode();
        InputStream stream = (code >= 400) ? conn.getErrorStream() : conn.getInputStream();
        String responseBody = "";
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                responseBody = sb.toString();
            }
        }
        return new HttpResponse(code, responseBody);
    }

    public static class HttpResponse {
        public final int statusCode;
        public final String body;

        public HttpResponse(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }
    }
}
