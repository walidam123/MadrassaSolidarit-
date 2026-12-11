package com.madrassa.common.event;

import com.madrassa.common.enums.MaterialDonationStatus;

import java.time.LocalDateTime;
import java.util.UUID;

/** Topic {@code donation.material.updated} : donation-service -> need-service, analytics-audit-service. */
public record MaterialDonationUpdatedEvent(
        UUID eventId,
        UUID donationId,
        UUID donorId,
        UUID needId,
        UUID categoryId,
        Integer proposedQuantity,
        Integer acceptedQuantity,
        MaterialDonationStatus oldStatus,
        MaterialDonationStatus newStatus,
        UUID actorId,
        LocalDateTime occurredAt) {
}
