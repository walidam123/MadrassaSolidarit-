package com.madrassa.logistics.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateDistributionRequest(
        @NotNull UUID donationId,
        UUID needId,
        @NotNull UUID beneficiaryStructureId,
        @NotNull @Min(1) Integer allocatedQuantity,
        @NotBlank String sourceType) {
}
