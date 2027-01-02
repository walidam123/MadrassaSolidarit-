package com.madrassa.logistics.entity;

import com.madrassa.common.entity.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Affectation d'un don (materiel ou acquis via fonds PayPal) a une structure beneficiaire (RF-23 / CU-21).
 */
@Entity
@Table(name = "distributions", indexes = {
        @Index(name = "idx_distribution_structure", columnList = "beneficiary_structure_id"),
        @Index(name = "idx_distribution_donation", columnList = "donation_id")
})
@SQLRestriction("deleted = false")
public class Distribution extends BaseEntity {

    @Column(name = "donation_id", nullable = false)
    private UUID donationId;

    /** Besoin cible optionnel (transmis dans logistics.delivery.confirmed pour actualiser le besoin). */
    @Column(name = "need_id")
    private UUID needId;

    @Column(name = "beneficiary_structure_id", nullable = false)
    private UUID beneficiaryStructureId;

    @Column(name = "allocated_quantity", nullable = false)
    private Integer allocatedQuantity;

    /** Ex: MATERIAL_DONATION ou PAYPAL_FUNDS. */
    @Column(name = "source_type", nullable = false, length = 40)
    private String sourceType;

    @Column(name = "distribution_date", nullable = false)
    private LocalDateTime distributionDate = LocalDateTime.now();

    /** Snapshot des details du don materiel pour affichage immediat cote beneficiaire et logistique. */
    @Column(name = "donation_description", length = 1000)
    private String donationDescription;

    @Column(name = "donation_condition", length = 30)
    private String donationCondition;

    @Column(name = "donation_pickup_city", length = 120)
    private String donationPickupCity;

    @Column(name = "donation_notes", length = 1000)
    private String donationNotes;

    /** Signalement d'anomalie ou de non-reception par la structure beneficiaire. */
    @Column(name = "issue_reported")
    private Boolean issueReported = Boolean.FALSE;

    @Column(name = "issue_type", length = 40)
    private String issueType;

    @Column(name = "issue_comment", length = 1000)
    private String issueComment;

    @Column(name = "issue_reported_at")
    private LocalDateTime issueReportedAt;

    @Column(name = "issue_reported_by_user_id")
    private UUID issueReportedByUserId;

    @Column(name = "issue_resolved")
    private Boolean issueResolved = Boolean.FALSE;

    @Column(name = "issue_resolution_note", length = 1000)
    private String issueResolutionNote;

    @Column(name = "issue_resolved_at")
    private LocalDateTime issueResolvedAt;

    @OneToOne(mappedBy = "distribution", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private ReceptionConfirmation receptionConfirmation;

    public boolean isConfirmed() {
        return receptionConfirmation != null;
    }

    public boolean hasIssueReported() {
        return Boolean.TRUE.equals(issueReported);
    }

    public boolean isIssueResolved() {
        return Boolean.TRUE.equals(issueResolved);
    }

    public UUID getDonationId() { return donationId; }
    public void setDonationId(UUID donationId) { this.donationId = donationId; }
    public UUID getNeedId() { return needId; }
    public void setNeedId(UUID needId) { this.needId = needId; }
    public UUID getBeneficiaryStructureId() { return beneficiaryStructureId; }
    public void setBeneficiaryStructureId(UUID beneficiaryStructureId) { this.beneficiaryStructureId = beneficiaryStructureId; }
    public Integer getAllocatedQuantity() { return allocatedQuantity; }
    public void setAllocatedQuantity(Integer allocatedQuantity) { this.allocatedQuantity = allocatedQuantity; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public LocalDateTime getDistributionDate() { return distributionDate; }
    public void setDistributionDate(LocalDateTime distributionDate) { this.distributionDate = distributionDate; }
    public String getDonationDescription() { return donationDescription; }
    public void setDonationDescription(String donationDescription) { this.donationDescription = donationDescription; }
    public String getDonationCondition() { return donationCondition; }
    public void setDonationCondition(String donationCondition) { this.donationCondition = donationCondition; }
    public String getDonationPickupCity() { return donationPickupCity; }
    public void setDonationPickupCity(String donationPickupCity) { this.donationPickupCity = donationPickupCity; }
    public String getDonationNotes() { return donationNotes; }
    public void setDonationNotes(String donationNotes) { this.donationNotes = donationNotes; }
    public Boolean getIssueReported() { return issueReported; }
    public void setIssueReported(Boolean issueReported) { this.issueReported = issueReported; }
    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }
    public String getIssueComment() { return issueComment; }
    public void setIssueComment(String issueComment) { this.issueComment = issueComment; }
    public LocalDateTime getIssueReportedAt() { return issueReportedAt; }
    public void setIssueReportedAt(LocalDateTime issueReportedAt) { this.issueReportedAt = issueReportedAt; }
    public UUID getIssueReportedByUserId() { return issueReportedByUserId; }
    public void setIssueReportedByUserId(UUID issueReportedByUserId) { this.issueReportedByUserId = issueReportedByUserId; }
    public Boolean getIssueResolved() { return issueResolved; }
    public void setIssueResolved(Boolean issueResolved) { this.issueResolved = issueResolved; }
    public String getIssueResolutionNote() { return issueResolutionNote; }
    public void setIssueResolutionNote(String issueResolutionNote) { this.issueResolutionNote = issueResolutionNote; }
    public LocalDateTime getIssueResolvedAt() { return issueResolvedAt; }
    public void setIssueResolvedAt(LocalDateTime issueResolvedAt) { this.issueResolvedAt = issueResolvedAt; }
    public ReceptionConfirmation getReceptionConfirmation() { return receptionConfirmation; }
    public void setReceptionConfirmation(ReceptionConfirmation receptionConfirmation) {
        this.receptionConfirmation = receptionConfirmation;
    }
}
