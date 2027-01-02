package com.madrassa.auth.dto;

import com.madrassa.common.enums.StructureType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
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
        @Size(max = 2000) String description,
        @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude) {

    /** Compatibilite avec l'ancien format (sans description ni GPS). */
    public StructureRequest(String name, StructureType type, String region, String province, String city,
                            String address, String documentUrl) {
        this(name, type, region, province, city, address, documentUrl, null, null, null);
    }

    /** Compatibilite avec l'ancien format (sans GPS). */
    public StructureRequest(String name, StructureType type, String region, String province, String city,
                            String address, String documentUrl, String description) {
        this(name, type, region, province, city, address, documentUrl, description, null, null);
    }
}