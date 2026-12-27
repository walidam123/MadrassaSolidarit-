package com.madrassa.auth.dto;

import com.madrassa.common.enums.StructureType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StructureRequest(
        @NotBlank String name,
        @NotNull StructureType type,
        @NotBlank String region,
        String province,
        @NotBlank String city,
        String address,
        String documentUrl,
        @Size(max = 2000) String description) {

    /** Compatibilite avec l'ancien format (sans description). */
    public StructureRequest(String name, StructureType type, String region, String province, String city,
                            String address, String documentUrl) {
        this(name, type, region, province, city, address, documentUrl, null);
    }
}