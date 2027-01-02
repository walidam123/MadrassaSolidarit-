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
        String donationDescription,
        String donationCondition,
        String donationPickupCity,
        String donationNotes,
        String collectionTitle,
        boolean confirmed,
        ReceptionConfirmationDto confirmation,
        DeliveryIssueDto issue) {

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

    public record DeliveryIssueDto(
            String type,
            String comment,
            LocalDateTime reportedAt,
            UUID reportedByUserId,
            boolean resolved,
            String resolutionNote,
            LocalDateTime resolvedAt) {

        public static DeliveryIssueDto from(Distribution d) {
            if (!d.hasIssueReported()) {
                return null;
            }
            return new DeliveryIssueDto(
                    d.getIssueType(),
                    d.getIssueComment(),
                    d.getIssueReportedAt(),
                    d.getIssueReportedByUserId(),
                    d.isIssueResolved(),
                    d.getIssueResolutionNote(),
                    d.getIssueResolvedAt());
        }
    }

    public static DistributionResponse from(Distribution d) {
        return from(d, d.getDonationDescription(), d.getDonationCondition(), d.getDonationPickupCity(),
                d.getDonationNotes(), null);
    }

    public static DistributionResponse from(Distribution d, String description, String condition,
                                            String pickupCity, String notes, String collectionTitle) {
        return new DistributionResponse(d.getId(), d.getDonationId(), d.getNeedId(),
                d.getBeneficiaryStructureId(), d.getAllocatedQuantity(), d.getSourceType(),
                d.getDistributionDate(), description, condition, pickupCity, notes, collectionTitle,
                d.isConfirmed(), ReceptionConfirmationDto.from(d.getReceptionConfirmation()),
                DeliveryIssueDto.from(d));
    }
}
