package com.madrassa.common.event;

import java.time.LocalDateTime;
import java.util.UUID;

/** Topic {@code logistics.delivery.confirmed} : logistics-service -> donation, need, analytics-audit. */
public record DeliveryConfirmedEvent(
        UUID eventId,
        UUID distributionId,
        UUID donationId,
        UUID needId,
        UUID beneficiaryStructureId,
        Integer receivedQuantity,
        UUID confirmedByUserId,
        String comment,
        LocalDateTime receivedAt) {
}
