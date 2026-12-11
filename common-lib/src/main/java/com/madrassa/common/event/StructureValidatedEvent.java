package com.madrassa.common.event;

import com.madrassa.common.enums.ValidationStatus;

import java.time.LocalDateTime;
import java.util.UUID;

/** Topic {@code structure.validated} : auth-user-service -> analytics-audit-service. */
public record StructureValidatedEvent(
        UUID eventId,
        UUID structureId,
        UUID userId,
        String structureName,
        String contactEmail,
        ValidationStatus status,
        String rejectionReason,
        UUID adminId,
        LocalDateTime occurredAt) {
}
