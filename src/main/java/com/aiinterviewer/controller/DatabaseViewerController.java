package com.aiinterviewer.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/admin/db")
public class DatabaseViewerController {

    private final JdbcTemplate jdbcTemplate;
    private static final Set<String> WHITELISTED_TABLES = Set.of(
            "users", "interview_sessions", "questions", "answers"
    );

    public DatabaseViewerController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/tables")
    public ResponseEntity<List<Map<String, Object>>> getTables() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (String table : WHITELISTED_TABLES) {
            Map<String, Object> info = new HashMap<>();
            info.put("name", table);
            try {
                Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
                info.put("rowCount", count != null ? count : 0L);
                info.put("status", "OK");
            } catch (Exception e) {
                info.put("rowCount", 0L);
                info.put("status", "ERROR: " + e.getMessage());
            }
            result.add(info);
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/tables/{tableName}")
    public ResponseEntity<Map<String, Object>> getTableData(@PathVariable String tableName) {
        String cleanTableName = tableName.toLowerCase().trim();
        if (!WHITELISTED_TABLES.contains(cleanTableName)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Unauthorized or invalid table name."));
        }

        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT * FROM " + cleanTableName + " ORDER BY id DESC LIMIT 100");
            
            List<String> columns = new ArrayList<>();
            if (!rows.isEmpty()) {
                columns.addAll(rows.get(0).keySet());
            } else {
                jdbcTemplate.query("SELECT * FROM " + cleanTableName + " LIMIT 1", rs -> {
                    int colCount = rs.getMetaData().getColumnCount();
                    for (int i = 1; i <= colCount; i++) {
                        columns.add(rs.getMetaData().getColumnName(i));
                    }
                    return null;
                });
            }

            Map<String, Object> response = new HashMap<>();
            response.put("tableName", cleanTableName);
            response.put("columns", columns);
            response.put("rows", rows);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", "Failed to retrieve data: " + e.getMessage()));
        }
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleGeneralError(Exception ex) {
        return ResponseEntity.status(500).body(Map.of("error", ex.getMessage() != null ? ex.getMessage() : "Database query error"));
    }
}
