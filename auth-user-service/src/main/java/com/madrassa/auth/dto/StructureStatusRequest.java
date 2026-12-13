package com.madrassa.auth.dto;

import com.madrassa.common.enums.ValidationStatus;
import jakarta.validation.constraints.NotNull;

/** status = APPROVED ou REJECTED ; reason obligatoire en cas de rejet. */
public record StructureStatusRequest(@NotNull ValidationStatus status, String reason) {
}