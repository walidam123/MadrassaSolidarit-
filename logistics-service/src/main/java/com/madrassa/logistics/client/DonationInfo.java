package com.madrassa.logistics.client;

import com.madrassa.common.enums.ItemCondition;
import com.madrassa.common.enums.MaterialDonationStatus;

import java.util.UUID;

/** Vue d'un don materiel renvoyee par donation-service (GET /api/donations/material/{id}). */
public record DonationInfo(
        UUID id,
        UUID needId,
        Integer proposedQuantity,
        Integer acceptedQuantity,
        Integer allocatedQuantity,
        Integer remainingQuantity,
        Integer deliveredQuantity,
        MaterialDonationStatus status,
        String description,
        ItemCondition condition,
        String pickupCity,
        String notes) {

    /** Constructeur de compatibilite pour les tests existants. */
    public DonationInfo(UUID id, UUID needId, Integer proposedQuantity, Integer acceptedQuantity,
                        Integer allocatedQuantity, Integer remainingQuantity, Integer deliveredQuantity,
                        MaterialDonationStatus status) {
        this(id, needId, proposedQuantity, acceptedQuantity, allocatedQuantity, remainingQuantity,
                deliveredQuantity, status, null, null, null, null);
    }
}
