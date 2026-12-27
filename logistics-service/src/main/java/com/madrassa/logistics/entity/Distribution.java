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

    @OneToOne(mappedBy = "distribution", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private ReceptionConfirmation receptionConfirmation;

    public boolean isConfirmed() {
        return receptionConfirmation != null;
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
    public ReceptionConfirmation getReceptionConfirmation() { return receptionConfirmation; }
    public void setReceptionConfirmation(ReceptionConfirmation receptionConfirmation) {
        this.receptionConfirmation = receptionConfirmation;
    }
}
