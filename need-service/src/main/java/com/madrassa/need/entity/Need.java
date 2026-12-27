package com.madrassa.need.entity;

import com.madrassa.common.entity.BaseEntity;
import com.madrassa.common.enums.NeedStatus;
import com.madrassa.common.enums.PriorityLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Besoin scolaire. Les montants (targetAmount / collectedAmount) sont exprimes en MAD.
 * La reference a la structure est un simple UUID (Database-per-Service, pas de FK inter-bases).
 */
@Entity
@Table(name = "needs", indexes = {
        @Index(name = "idx_needs_region", columnList = "region"),
        @Index(name = "idx_needs_category", columnList = "category_id"),
        @Index(name = "idx_needs_status", columnList = "status")
})
@SQLRestriction("deleted = false")
public class Need extends BaseEntity {

    @Column(name = "beneficiary_structure_id", nullable = false)
    private UUID beneficiaryStructureId;

    @Column(name = "beneficiary_structure_name", length = 200)
    private String beneficiaryStructureName;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(name = "required_quantity", nullable = false)
    private Integer requiredQuantity;

    @Column(name = "covered_quantity", nullable = false)
    private Integer coveredQuantity = 0;

    @Column(name = "target_amount", precision = 14, scale = 2)
    private BigDecimal targetAmount;

    @Column(name = "collected_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal collectedAmount = BigDecimal.ZERO;

    @Column(name = "accepts_financial", nullable = false)
    private boolean acceptsFinancial;

    private String region;
    private String province;
    private String city;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PriorityLevel priority = PriorityLevel.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NeedStatus status = NeedStatus.OPEN;

    public void addCoveredQuantity(int quantity) {
        this.coveredQuantity = this.coveredQuantity + quantity;
    }

    public void addCollectedAmount(BigDecimal amount) {
        this.collectedAmount = this.collectedAmount.add(amount);
    }

    /**
     * RG-03 : recalcule le statut. SATISFIED des que la quantite requise OU le montant cible est atteint (100 %),
     * PARTIALLY_COVERED des qu'il y a une couverture. N'agit que sur un besoin OPEN / PARTIALLY_COVERED.
     */
    public void updateCoverage() {
        if (status != NeedStatus.OPEN && status != NeedStatus.PARTIALLY_COVERED) {
            return;
        }
        boolean quantityReached = requiredQuantity != null && requiredQuantity > 0
                && coveredQuantity >= requiredQuantity;
        boolean amountReached = acceptsFinancial && targetAmount != null && targetAmount.signum() > 0
                && collectedAmount.compareTo(targetAmount) >= 0;
        if (quantityReached || amountReached) {
            status = NeedStatus.SATISFIED;
        } else if (coveredQuantity > 0 || collectedAmount.signum() > 0) {
            status = NeedStatus.PARTIALLY_COVERED;
        } else {
            status = NeedStatus.OPEN;
        }
    }

    public void cancel() {
        this.status = NeedStatus.CANCELLED;
    }

    public int remainingQuantity() {
        return Math.max(0, requiredQuantity - coveredQuantity);
    }

    /** Reste a financer (MAD), null si le besoin n'accepte pas de dons financiers. */
    public BigDecimal remainingAmount() {
        if (!acceptsFinancial || targetAmount == null) {
            return null;
        }
        return targetAmount.subtract(collectedAmount).max(BigDecimal.ZERO);
    }

    public UUID getBeneficiaryStructureId() { return beneficiaryStructureId; }
    public void setBeneficiaryStructureId(UUID id) { this.beneficiaryStructureId = id; }
    public String getBeneficiaryStructureName() { return beneficiaryStructureName; }
    public void setBeneficiaryStructureName(String name) { this.beneficiaryStructureName = name; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getRequiredQuantity() { return requiredQuantity; }
    public void setRequiredQuantity(Integer requiredQuantity) { this.requiredQuantity = requiredQuantity; }
    public Integer getCoveredQuantity() { return coveredQuantity; }
    public void setCoveredQuantity(Integer coveredQuantity) { this.coveredQuantity = coveredQuantity; }
    public BigDecimal getTargetAmount() { return targetAmount; }
    public void setTargetAmount(BigDecimal targetAmount) { this.targetAmount = targetAmount; }
    public BigDecimal getCollectedAmount() { return collectedAmount; }
    public void setCollectedAmount(BigDecimal collectedAmount) { this.collectedAmount = collectedAmount; }
    public boolean isAcceptsFinancial() { return acceptsFinancial; }
    public void setAcceptsFinancial(boolean acceptsFinancial) { this.acceptsFinancial = acceptsFinancial; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public String getProvince() { return province; }
    public void setProvince(String province) { this.province = province; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public PriorityLevel getPriority() { return priority; }
    public void setPriority(PriorityLevel priority) { this.priority = priority; }
    public NeedStatus getStatus() { return status; }
    public void setStatus(NeedStatus status) { this.status = status; }
}
