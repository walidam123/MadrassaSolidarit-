package com.madrassa.logistics.dto;

import com.madrassa.logistics.entity.Distribution;
import com.madrassa.logistics.entity.ReceptionConfirmation;

import java.time.LocalDateTime;
import java.util.UUID;

public record DistributionResponse(
        UUID id,
        UUID donationId,
        UUID needId,
        UUID beneficiaryStructureId,
        Integer allocatedQuantity,
        String sourceType,
        LocalDateTime distributionDate,
        boolean confirmed,
        ReceptionConfirmationDto confirmation) {

    public record ReceptionConfirmationDto(
            UUID id,
            Integer receivedQuantity,
            LocalDateTime receivedAt,
            String comment,
            UUID confirmedByUserId) {

        public static ReceptionConfirmationDto from(ReceptionConfirmation c) {
            if (c == null) {
                return null;
            }
            return new ReceptionConfirmationDto(c.getId(), c.getReceivedQuantity(), c.getReceivedAt(),
                    c.getComment(), c.getConfirmedByUserId());
        }
    }

    public static DistributionResponse from(Distribution d) {
        return new DistributionResponse(d.getId(), d.getDonationId(), d.getNeedId(),
                d.getBeneficiaryStructureId(), d.getAllocatedQuantity(), d.getSourceType(),
                d.getDistributionDate(), d.isConfirmed(),
                ReceptionConfirmationDto.from(d.getReceptionConfirmation()));
    }
}
