package com.madrassa.auth.dto;

import com.madrassa.common.enums.StructureType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record StructureRequest(
        @NotBlank String name,
        @NotNull StructureType type,
        @NotBlank String region,
        String province,
        @NotBlank String city,
        String address,
        String documentUrl) {
}