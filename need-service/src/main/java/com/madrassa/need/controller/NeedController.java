package com.madrassa.need.controller;

import com.madrassa.common.enums.NeedStatus;
import com.madrassa.common.enums.PriorityLevel;
import com.madrassa.need.dto.CreateNeedRequest;
import com.madrassa.need.dto.NeedResponse;
import com.madrassa.need.dto.NeedStatsResponse;
import com.madrassa.need.security.AuthenticatedUser;
import com.madrassa.need.service.NeedService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/needs")
@Tag(name = "Besoins")
public class NeedController {

    private final NeedService needService;

    public NeedController(NeedService needService) {
        this.needService = needService;
    }

    @GetMapping
    @SecurityRequirements
    @Operation(summary = "Recherche paginee et filtrage multicritere (public)")
    public Page<NeedResponse> search(
            @RequestParam(required = false) UUID structureId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) String province,
            @RequestParam(required = false) NeedStatus status,
            @RequestParam(required = false) PriorityLevel priority,
            @RequestParam(required = false) Boolean acceptsFinancial,
            @RequestParam(required = false, name = "q") String keyword,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return needService.search(structureId, categoryId, region, province, status, priority, acceptsFinancial,
                keyword, pageable);
    }

    @GetMapping("/stats")
    @SecurityRequirements
    @Operation(summary = "Synthese statistique des besoins par statut, region et categorie (public)")
    public NeedStatsResponse stats() {
        return needService.getStats();
    }

    @GetMapping("/{id}")
    @SecurityRequirements
    @Operation(summary = "Detail d'un besoin (public)")
    public NeedResponse get(@PathVariable UUID id) {
        return needService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('BENEFICIARY')")
    @Operation(summary = "Publie un besoin (structure APPROVED uniquement)")
    public NeedResponse create(@AuthenticationPrincipal AuthenticatedUser user,
                               @Valid @RequestBody CreateNeedRequest request) {
        return needService.create(user, request);
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('BENEFICIARY','ADMIN')")
    @Operation(summary = "Annule un besoin sans don lie (CU-15 / RF-10)")
    public NeedResponse cancel(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser user) {
        return needService.cancel(id, user);
    }
}
