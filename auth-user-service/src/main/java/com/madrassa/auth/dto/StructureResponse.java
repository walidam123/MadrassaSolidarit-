package com.madrassa.auth.dto;

import com.madrassa.common.enums.StructureType;
import com.madrassa.common.enums.ValidationStatus;

import java.util.UUID;

public record StructureResponse(
        UUID id,
        String name,
        StructureType type,
        String region,
        String province,
        String city,
        String address,
        Double latitude,
        Double longitude,
        String documentUrl,
        String description,
        ValidationStatus validationStatus,
        String rejectionReason) {
}