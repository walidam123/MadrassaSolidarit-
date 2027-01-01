package com.madrassa.analytics.controller;

import com.madrassa.analytics.dto.AuditLogResponse;
import com.madrassa.analytics.service.AnalyticsQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/audit")
@PreAuthorize("hasAnyRole('ADMIN','LOGISTICS')")
@Tag(name = "Journal d'audit")
public class AuditController {

    private final AnalyticsQueryService queryService;

    public AuditController(AnalyticsQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/logs")
    @Operation(summary = "Consultation paginee du journal d'audit immuable (CU-23)")
    public Page<AuditLogResponse> list(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) UUID entityId,
            @PageableDefault(size = 10, sort = "changedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return queryService.listAuditLogs(entityType, entityId, pageable);
    }
}
