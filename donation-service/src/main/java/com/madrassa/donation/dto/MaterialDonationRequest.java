package com.madrassa.donation.dto;

import com.madrassa.common.enums.ItemCondition;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record MaterialDonationRequest(
        /** Besoin cible ; null = don libre. */
        UUID needId,
        @NotNull UUID categoryId,
        @NotBlank String description,
        @NotNull ItemCondition condition,
        @NotNull @Min(1) Integer proposedQuantity,
        @NotBlank String pickupCity,
        String notes) {
}