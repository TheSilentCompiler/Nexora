package com.nexora.controller;

import com.nexora.dto.response.ApiResponse;
import com.nexora.util.FeatureSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/integrations")
public class IntegrationController {
    private final JdbcTemplate db;

    public IntegrationController(JdbcTemplate db) {
        this.db = db;
    }

    @GetMapping
    public ApiResponse<?> integrations(Authentication auth) {
        long studentId = FeatureSupport.student(auth);
        return ApiResponse.ok("University integration status", FeatureSupport.rows(db, """
            SELECT ic.integration_type AS integrationType, ic.status,
                   ic.access_method AS accessMethod, ic.notes
            FROM integration_configs ic
            JOIN students s ON s.university_id = ic.university_id
            WHERE s.id = ?
            ORDER BY ic.integration_type
            """, studentId));
    }

    @GetMapping("/sync-logs")
    public ApiResponse<?> syncLogs(Authentication auth,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        long studentId = FeatureSupport.student(auth);
        var rows = FeatureSupport.rows(db, """
            SELECT l.id, c.integration_type AS integrationType,
                   l.data_type AS dataType, l.status,
                   l.records_created AS recordsCreated,
                   l.records_updated AS recordsUpdated,
                   l.records_skipped AS recordsSkipped,
                   l.error_message AS errorMessage,
                   l.started_at AS startedAt,
                   l.finished_at AS finishedAt
            FROM sync_logs l
            JOIN integration_configs c ON c.id = l.integration_config_id
            WHERE l.student_id = ?
            ORDER BY l.started_at DESC
            """, studentId);
        return ApiResponse.ok("Import and synchronization history", FeatureSupport.page(rows, page, size));
    }
}
