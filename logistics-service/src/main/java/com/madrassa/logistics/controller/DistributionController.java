package com.madrassa.logistics.controller;

import com.madrassa.logistics.dto.ConfirmReceptionRequest;
import com.madrassa.logistics.dto.CreateDistributionRequest;
import com.madrassa.logistics.dto.DistributionResponse;
import com.madrassa.logistics.dto.ReportDeliveryIssueRequest;
import com.madrassa.logistics.dto.ResolveDeliveryIssueRequest;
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
@RequestMapping("/api/logistics/distributions")
@Tag(name = "Distributions & Receptions", description = "Affectation aux beneficiaires et confirmation de reception")
public class DistributionController {

    private final LogisticsService logisticsService;

    public DistributionController(LogisticsService logisticsService) {
        this.logisticsService = logisticsService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
    @Operation(summary = "Affecte un don (materiel ou fonds PayPal) a une structure beneficiaire")
    public DistributionResponse create(@Valid @RequestBody CreateDistributionRequest request) {
        return logisticsService.createDistribution(request);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN','BENEFICIARY')")
    @Operation(summary = "Liste les distributions (restreint automatiquement a la structure du BENEFICIARY)")
    public Page<DistributionResponse> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) UUID structureId,
            @PageableDefault(size = 5, sort = "distributionDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return logisticsService.listDistributions(user, structureId, pageable);
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAnyRole('BENEFICIARY','ADMIN')")
    @Operation(summary = "Confirme la reception du materiel et publie logistics.delivery.confirmed")
    public DistributionResponse confirm(@PathVariable UUID id,
                                        @AuthenticationPrincipal AuthenticatedUser user,
                                        @Valid @RequestBody ConfirmReceptionRequest request) {
        return logisticsService.confirmReception(id, user, request);
    }

    @PostMapping("/{id}/report-issue")
    @PreAuthorize("hasAnyRole('BENEFICIARY','ADMIN')")
    @Operation(summary = "Signale une non-reception ou une erreur sur le don a destination de la logistique")
    public DistributionResponse reportIssue(@PathVariable UUID id,
                                            @AuthenticationPrincipal AuthenticatedUser user,
                                            @Valid @RequestBody ReportDeliveryIssueRequest request) {
        return logisticsService.reportDeliveryIssue(id, user, request);
    }

    @PatchMapping("/{id}/resolve-issue")
    @PreAuthorize("hasAnyRole('LOGISTICS','ADMIN')")
    @Operation(summary = "Marque une anomalie de livraison comme prise en charge avec note de reponse")
    public DistributionResponse resolveIssue(@PathVariable UUID id,
                                             @Valid @RequestBody(required = false) ResolveDeliveryIssueRequest request) {
        return logisticsService.resolveDeliveryIssue(id, request);
    }
}
