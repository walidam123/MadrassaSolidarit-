package com.madrassa.logistics.client;

import com.madrassa.common.enums.MaterialDonationStatus;

import java.util.UUID;

/** Vue minimale d'un don materiel renvoyee par donation-service (GET /api/donations/material/{id}). */
public record DonationInfo(
        UUID id,
        UUID needId,
        Integer proposedQuantity,
        Integer acceptedQuantity,
        Integer allocatedQuantity,
        Integer remainingQuantity,
        Integer deliveredQuantity,
        MaterialDonationStatus status) {
}
