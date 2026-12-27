package com.madrassa.logistics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

public record CreateCollectionRequest(
        @NotBlank String title,
        @NotNull LocalDateTime scheduledDate,
        @NotBlank String pickupZone,
        @NotEmpty Set<UUID> donationIds) {
}
