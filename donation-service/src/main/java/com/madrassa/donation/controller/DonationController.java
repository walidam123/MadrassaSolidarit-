package com.madrassa.donation.controller;

import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.donation.dto.AcceptMaterialDonationRequest;
import com.madrassa.donation.dto.AllocateMaterialDonationRequest;
import com.madrassa.donation.dto.MaterialDonationRequest;
import com.madrassa.donation.dto.MaterialDonationResponse;
import com.madrassa.donation.security.AuthenticatedUser;
import com.madrassa.donation.service.MaterialDonationService;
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
@RequestMapping("/api/donations/material")
@Tag(name = "Dons materiels")
public class DonationController {

    private final MaterialDonationService materialDonationService;

    public DonationController(MaterialDonationService materialDonationService) {
        this.materialDonationService = materialDonationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('DONOR')")
    @Operation(summary = "Propose un don materiel (lie a un besoin verifie via Feign, ou libre)")
    public MaterialDonationResponse propose(@AuthenticationPrincipal AuthenticatedUser donor,
                                            @Valid @RequestBody MaterialDonationRequest request) {
        return materialDonationService.propose(donor, request);
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('DONOR')")
    @Operation(summary = "Liste paginee des dons materiels du donateur connecte (RF-15)")
    public Page<MaterialDonationResponse> myDonations(
            @AuthenticationPrincipal AuthenticatedUser donor,
            @PageableDefault(size = 5, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return materialDonationService.listMine(donor.userId(), pageable);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
    @Operation(summary = "Liste paginee des dons materiels (LOGISTICS, ADMIN)")
    public Page<MaterialDonationResponse> listAll(
            @RequestParam(required = false) MaterialDonationStatus status,
            @PageableDefault(size = 5, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return materialDonationService.listAll(status, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
    @Operation(summary = "Detail d'un don materiel avec son stock restant (LOGISTICS, ADMIN)")
    public MaterialDonationResponse getById(@PathVariable UUID id) {
        return materialDonationService.getById(id);
    }

    @PatchMapping("/{id}/accept")
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
    @Operation(summary = "Accepte un don materiel (acceptedQuantity <= proposedQuantity)")
    public MaterialDonationResponse accept(@PathVariable UUID id,
                                           @Valid @RequestBody AcceptMaterialDonationRequest request,
                                           @AuthenticationPrincipal AuthenticatedUser user) {
        return materialDonationService.accept(id, request.acceptedQuantity(), user.userId());
    }

    @PatchMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
    @Operation(summary = "Refuse une proposition de don materiel")
    public MaterialDonationResponse reject(@PathVariable UUID id,
                                           @AuthenticationPrincipal AuthenticatedUser user) {
        return materialDonationService.reject(id, user.userId());
    }

    @PostMapping("/{id}/collect")
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
    @Operation(summary = "Passe un don ACCEPTED au statut IN_COLLECTION (planification d'une collecte)")
    public MaterialDonationResponse markInCollection(@PathVariable UUID id,
                                                     @AuthenticationPrincipal AuthenticatedUser user) {
        return materialDonationService.markInCollection(id, user.userId());
    }

    @PostMapping("/{id}/collected")
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
    @Operation(summary = "Passe un don IN_COLLECTION au statut COLLECTED (collecte terminee)")
    public MaterialDonationResponse markCollected(@PathVariable UUID id,
                                                  @AuthenticationPrincipal AuthenticatedUser user) {
        return materialDonationService.markCollected(id, user.userId());
    }

    @PostMapping("/{id}/release-collection")
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
    @Operation(summary = "Remet un don IN_COLLECTION au statut ACCEPTED (collecte annulee)")
    public MaterialDonationResponse releaseFromCollection(@PathVariable UUID id,
                                                          @AuthenticationPrincipal AuthenticatedUser user) {
        return materialDonationService.releaseFromCollection(id, user.userId());
    }

    @PostMapping("/{id}/allocate")
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
    @Operation(summary = "Deduit la quantite allouee du stock disponible d'un don COLLECTED")
    public MaterialDonationResponse allocate(@PathVariable UUID id,
                                             @Valid @RequestBody AllocateMaterialDonationRequest request) {
        return materialDonationService.allocate(id, request.quantity());
    }

    @PostMapping("/{id}/deallocate")
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
    @Operation(summary = "Restitue la quantite allouee au stock disponible (compensation Saga)")
    public MaterialDonationResponse deallocate(@PathVariable UUID id,
                                               @Valid @RequestBody AllocateMaterialDonationRequest request) {
        return materialDonationService.deallocate(id, request.quantity());
    }

    @PostMapping("/{id}/distributed")
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN','BENEFICIARY')")
    @Operation(summary = "Passe un don au statut DISTRIBUTED une fois toutes ses livraisons confirmees")
    public MaterialDonationResponse markDistributed(@PathVariable UUID id,
                                                    @AuthenticationPrincipal AuthenticatedUser user) {
        return materialDonationService.markDistributed(id, user.userId());
    }
}
