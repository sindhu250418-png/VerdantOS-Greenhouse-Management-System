package com.greenhouse.db;

import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * JDBC Connection Manager for MySQL Database.
 * Reads configuration from environment variables or java_backend/db.properties.
 */
public class DatabaseConnection {
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/greenhouse_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";
    private static final String DEFAULT_DRIVER = "com.mysql.cj.jdbc.Driver";

    private static String url = DEFAULT_URL;
    private static String user = DEFAULT_USER;
    private static String password = DEFAULT_PASSWORD;
    private static String driverClass = DEFAULT_DRIVER;
    private static boolean initialized = false;

    private static synchronized void loadConfig() {
        if (initialized) {
            return;
        }
        Properties props = new Properties();
        String[] candidatePaths = {"java_backend/db.properties", "db.properties"};
        for (String path : candidatePaths) {
            try (FileInputStream fis = new FileInputStream(path)) {
                props.load(fis);
                break;
            } catch (IOException ignored) {
                // Try next path or fall back to defaults/env
            }
        }
        url = getSetting("MYSQL_URL", props.getProperty("db.url", DEFAULT_URL));
        user = getSetting("MYSQL_USER", props.getProperty("db.user", DEFAULT_USER));
        password = getSetting("MYSQL_PASSWORD", props.getProperty("db.password", DEFAULT_PASSWORD));
        driverClass = getSetting("MYSQL_DRIVER", props.getProperty("db.driver", DEFAULT_DRIVER));
        initialized = true;
    }

    private static String getSetting(String envKey, String fallback) {
        String envVal = System.getenv(envKey);
        return (envVal != null && !envVal.isEmpty()) ? envVal : fallback;
    }

    /**
     * Opens and returns a live JDBC Connection to MySQL.
     */
    public static Connection getConnection() throws SQLException {
        loadConfig();
        try {
            Class.forName(driverClass);
        } catch (ClassNotFoundException e) {
            throw new SQLException(
                    "MySQL JDBC Driver (" + driverClass + ") not found on classpath. "
                            + "Place mysql-connector-j-*.jar inside java_backend/lib/.", e);
        }
        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Checks whether the MySQL JDBC driver and database server are reachable.
     */
    public static String checkStatus() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed() ? "CONNECTED" : "DISCONNECTED";
        } catch (SQLException e) {
            return "UNAVAILABLE: " + e.getMessage();
        }
    }

    public static String getUrl() {
        loadConfig();
        return url;
    }
}
