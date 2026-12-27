package com.madrassa.auth.dto;

import com.madrassa.common.enums.StructureType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateStructureRequest(
        @NotBlank String name,
        @NotNull StructureType type,
        @NotBlank String region,
        String province,
        @NotBlank String city,
        String address,
        @Size(max = 2000) String description) {
}