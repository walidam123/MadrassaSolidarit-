package com.madrassa.analytics.dto;

import com.madrassa.analytics.entity.StatusAuditLog;

import java.time.LocalDateTime;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        String entityType,
        UUID entityId,
        String oldStatus,
        String newStatus,
        UUID actorId,
        LocalDateTime changedAt,
        String comment) {

    public static AuditLogResponse from(StatusAuditLog l) {
        return new AuditLogResponse(l.getId(), l.getEntityType(), l.getEntityId(), l.getOldStatus(),
                l.getNewStatus(), l.getActorId(), l.getChangedAt(), l.getComment());
    }
}
