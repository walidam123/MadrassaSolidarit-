package com.madrassa.auth.controller;

import com.madrassa.auth.dto.StructureResponse;
import com.madrassa.auth.dto.StructureStatusRequest;
import com.madrassa.auth.service.StructureService;
import com.madrassa.common.enums.ValidationStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/structures")
@Tag(name = "Administration des structures", description = "Validation ADMIN et consultation LOGISTICS")
public class AdminStructureController {

    private final StructureService structureService;

    public AdminStructureController(StructureService structureService) {
        this.structureService = structureService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','LOGISTICS')")
    @Operation(summary = "Liste paginee des structures (filtre optionnel par statut, ex. PENDING ou APPROVED)")
    public Page<StructureResponse> list(
            @RequestParam(required = false) ValidationStatus status,
            @PageableDefault(size = 5, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return structureService.list(status, pageable);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Approuve ou rejette une structure ; publie l'evenement Kafka structure.validated")
    public StructureResponse updateStatus(@PathVariable UUID id,
                                          @Valid @RequestBody StructureStatusRequest request,
                                          Authentication authentication) {
        return structureService.updateStatus(id, request, UUID.fromString(authentication.getName()));
    }
}
