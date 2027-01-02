package com.madrassa.auth.controller;

import com.madrassa.auth.dto.StructureResponse;
import com.madrassa.auth.service.StructureService;
import com.madrassa.common.enums.StructureType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Annuaire public des ecoles et associations validees (accessible aux visiteurs et donateurs). */
@RestController
@RequestMapping("/api/structures")
@Tag(name = "Annuaire public des structures", description = "Consultation des ecoles et associations validees")
public class PublicStructureController {

    private final StructureService structureService;

    public PublicStructureController(StructureService structureService) {
        this.structureService = structureService;
    }

    @GetMapping
    @SecurityRequirements
    @Operation(summary = "Liste paginee des ecoles et associations validees (public)")
    public Page<StructureResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) StructureType type,
            @PageableDefault(size = 10, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        return structureService.listPublicApproved(q, region, type, pageable);
    }

    @GetMapping("/{id}")
    @SecurityRequirements
    @Operation(summary = "Fiche detaillee d'une ecole ou association validee avec adresse et localisation (public)")
    public StructureResponse getById(@PathVariable UUID id) {
        return structureService.getPublicApproved(id);
    }
}
