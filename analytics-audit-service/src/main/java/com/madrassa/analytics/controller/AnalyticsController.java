package com.madrassa.analytics.controller;

import com.madrassa.analytics.dto.AuditLogResponse;
import com.madrassa.analytics.dto.DashboardResponse;
import com.madrassa.analytics.dto.PublicImpactSummary;
import com.madrassa.analytics.service.AnalyticsQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/analytics")
@Tag(name = "Statistiques & Reporting")
public class AnalyticsController {

    private static final MediaType CSV_UTF8 = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final AnalyticsQueryService queryService;

    public AnalyticsController(AnalyticsQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/public/summary")
    @SecurityRequirements
    @Operation(summary = "Indicateurs publics d'impact (Visiteur)")
    public PublicImpactSummary publicSummary() {
        return queryService.getPublicSummary();
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN','LOGISTICS')")
    @Operation(summary = "Tableau de bord global et operationnel (ADMIN, LOGISTICS)")
    public DashboardResponse dashboard() {
        return queryService.getDashboard();
    }

    @GetMapping("/audit")
    @PreAuthorize("hasAnyRole('ADMIN','LOGISTICS')")
    @Operation(summary = "Journal d'audit pagine (filtrable par entityType et entityId)")
    public Page<AuditLogResponse> auditLogs(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) UUID entityId,
            @PageableDefault(size = 25, sort = "changedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return queryService.listAuditLogs(entityType, entityId, pageable);
    }

    @GetMapping("/export/audit.csv")
    @PreAuthorize("hasAnyRole('ADMIN','LOGISTICS')")
    @Operation(summary = "Export CSV du journal d'audit (RF-30 / CU-31)")
    public ResponseEntity<byte[]> exportAuditCsv() {
        return ResponseEntity.ok()
                .contentType(CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("madrassa-audit-logs.csv").build().toString())
                .body(queryService.exportAuditCsv());
    }

    @GetMapping("/export/metrics.csv")
    @PreAuthorize("hasAnyRole('ADMIN','LOGISTICS')")
    @Operation(summary = "Export CSV des snapshots quotidiens de statistiques (RF-30 / CU-31)")
    public ResponseEntity<byte[]> exportMetricsCsv() {
        return ResponseEntity.ok()
                .contentType(CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("madrassa-daily-metrics.csv").build().toString())
                .body(queryService.exportMetricsCsv());
    }
}
