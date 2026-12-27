package com.madrassa.logistics.controller;

import com.madrassa.common.enums.CollectionStatus;
import com.madrassa.logistics.dto.CollectionResponse;
import com.madrassa.logistics.dto.CreateCollectionRequest;
import com.madrassa.logistics.security.AuthenticatedUser;
import com.madrassa.logistics.service.LogisticsService;
import io.swagger.v3.oas.annotations.Operation;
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
@RequestMapping("/api/logistics/collections")
@PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
@Tag(name = "Collectes", description = "Planification et suivi des operations de collecte")
public class CollectionController {

    private final LogisticsService logisticsService;

    public CollectionController(LogisticsService logisticsService) {
        this.logisticsService = logisticsService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Planifie une operation de collecte et passe les dons materiels a IN_COLLECTION")
    public CollectionResponse plan(@AuthenticationPrincipal AuthenticatedUser user,
                                   @Valid @RequestBody CreateCollectionRequest request) {
        return logisticsService.planCollection(user, request);
    }

    @GetMapping
    @Operation(summary = "Liste paginee des operations de collecte")
    public Page<CollectionResponse> list(
            @RequestParam(required = false) CollectionStatus status,
            @PageableDefault(size = 20, sort = "scheduledDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return logisticsService.listCollections(status, pageable);
    }

    @PatchMapping("/{id}/start")
    @Operation(summary = "Demarre une collecte (PLANNED -> IN_PROGRESS)")
    public CollectionResponse start(@PathVariable UUID id) {
        return logisticsService.startCollection(id);
    }

    @PatchMapping("/{id}/complete")
    @Operation(summary = "Termine une collecte (IN_PROGRESS/PLANNED -> COMPLETED)")
    public CollectionResponse complete(@PathVariable UUID id) {
        return logisticsService.completeCollection(id);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Annule une collecte")
    public CollectionResponse cancel(@PathVariable UUID id) {
        return logisticsService.cancelCollection(id);
    }
}
