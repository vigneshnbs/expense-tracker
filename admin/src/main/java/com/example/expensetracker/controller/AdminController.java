package com.example.expensetracker.controller;

import com.example.expensetracker.service.DataMigrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final DataMigrationService dataMigrationService;

    /**
     * Validate Google Sheets connection and return current data counts.
     */
    @GetMapping("/validate")
    public ResponseEntity<Map<String, Object>> validateConnection() {
        return ResponseEntity.ok(dataMigrationService.validateConnection());
    }

    /**
     * Trigger data migration.
     *
     * Currently validates connectivity since MySQL source is disabled.
     * To perform a full migration from MySQL:
     *   1. Re-enable MySQL datasource in application.properties
     *   2. Add JPA source repositories
     *   3. Update DataMigrationService to read from MySQL and write to Sheets
     */
    @PostMapping("/migrate")
    public ResponseEntity<Map<String, Object>> migrate() {
        Map<String, Object> result = dataMigrationService.validateConnection();
        result.put("message", "Google Sheets connection validated. " +
                "To migrate from MySQL, re-enable MySQL datasource and add JPA source repositories. " +
                "See DataMigrationService for instructions.");
        return ResponseEntity.ok(result);
    }
}
