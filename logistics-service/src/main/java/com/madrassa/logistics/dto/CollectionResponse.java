package com.madrassa.logistics.dto;

import com.madrassa.common.enums.CollectionStatus;
import com.madrassa.logistics.entity.CollectionOperation;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

public record CollectionResponse(
        UUID id,
        String title,
        LocalDateTime scheduledDate,
        String pickupZone,
        UUID coordinatorId,
        CollectionStatus status,
        Set<UUID> donationIds,
        LocalDateTime createdAt) {

    public static CollectionResponse from(CollectionOperation op) {
        return new CollectionResponse(op.getId(), op.getTitle(), op.getScheduledDate(), op.getPickupZone(),
                op.getCoordinatorId(), op.getStatus(), Set.copyOf(op.getDonationIds()), op.getCreatedAt());
    }
}
