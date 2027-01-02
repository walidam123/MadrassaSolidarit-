package com.madrassa.donation.dto;

import com.madrassa.common.enums.ItemCondition;
import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.donation.entity.MaterialDonation;

import java.time.LocalDateTime;
import java.util.UUID;

public record MaterialDonationResponse(
        UUID id,
        UUID donorId,
        UUID needId,
        UUID categoryId,
        String description,
        ItemCondition condition,
        Integer proposedQuantity,
        Integer acceptedQuantity,
        Integer allocatedQuantity,
        Integer remainingQuantity,
        Integer deliveredQuantity,
        String pickupCity,
        String notes,
        MaterialDonationStatus status,
        LocalDateTime createdAt) {

    public static MaterialDonationResponse from(MaterialDonation d) {
        return new MaterialDonationResponse(
                d.getId(), d.getDonorId(), d.getNeedId(), d.getCategoryId(),
                d.getDescription(), d.getCondition(),
                d.getProposedQuantity(), d.getAcceptedQuantity(),
                d.safeAllocatedQuantity(), d.remainingQuantity(), d.safeDeliveredQuantity(),
                d.getPickupCity(), d.getNotes(), d.getStatus(), d.getCreatedAt());
    }
}
