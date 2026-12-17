package com.intellistock.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Basic health check endpoint to verify that Spring Boot and MySQL are connected.
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final DataSource dataSource;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> checkHealth() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("application", "IntelliStock AI Backend");
        response.put("timestamp", Instant.now().toString());

        try (Connection connection = dataSource.getConnection()) {
            boolean valid = connection.isValid(2);
            response.put("status", valid ? "UP" : "DEGRADED");
            response.put("database", valid ? "CONNECTED" : "UNAVAILABLE");
            response.put("databaseProduct", connection.getMetaData().getDatabaseProductName());
            return ResponseEntity.ok(response);
        } catch (Exception ex) {
            response.put("status", "DOWN");
            response.put("database", "DISCONNECTED");
            response.put("error", ex.getMessage());
            return ResponseEntity.status(503).body(response);
        }
    }
}
