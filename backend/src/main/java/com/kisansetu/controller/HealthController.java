package com.kisansetu.controller;

import com.kisansetu.config.RuntimeLifecycleMonitor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    @Autowired(required = false)
    private RuntimeLifecycleMonitor runtimeLifecycleMonitor;

    @GetMapping
    public ResponseEntity<Map<String, Object>> healthCheck() {
        Map<String, Object> status = new LinkedHashMap<>();
        String dbStatus = runtimeLifecycleMonitor != null ? runtimeLifecycleMonitor.checkDatabaseStatus() : "UP";
        boolean healthy = "UP".equals(dbStatus) || "UNCONFIGURED".equals(dbStatus);
        status.put("status", healthy ? "UP" : "DEGRADED");
        status.put("databaseStatus", dbStatus);
        status.put("app", "KisanSetu Agricultural Decision Support System");
        status.put("version", "1.0.0");
        status.put("roleMode", "FARMER_AND_ADMIN");
        if (runtimeLifecycleMonitor != null) {
            status.put("connectionPool", runtimeLifecycleMonitor.getHikariPoolStats());
        }
        status.put("timestamp", LocalDateTime.now());
        return ResponseEntity.ok(status);
    }
}

