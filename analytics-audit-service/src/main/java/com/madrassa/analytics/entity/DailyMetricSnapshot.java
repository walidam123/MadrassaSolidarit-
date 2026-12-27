package com.madrassa.analytics.entity;

import com.madrassa.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Snapshot quotidien des indicateurs consolides par date, region et categorie (Sous-diagramme 3).
 */
@Entity
@Table(name = "daily_metrics_snapshots",
        uniqueConstraints = @UniqueConstraint(name = "uk_snapshot_date_region_cat",
                columnNames = {"snapshot_date", "region", "category_name"}),
        indexes = @Index(name = "idx_snapshot_date", columnList = "snapshot_date"))
public class DailyMetricSnapshot extends BaseEntity {

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Column(nullable = false, length = 100)
    private String region = "GLOBAL";

    @Column(name = "category_name", nullable = false, length = 100)
    private String categoryName = "ALL";

    @Column(name = "satisfied_needs_count", nullable = false)
    private Integer satisfiedNeedsCount = 0;

    @Column(name = "pending_needs_count", nullable = false)
    private Integer pendingNeedsCount = 0;

    @Column(name = "total_material_units", nullable = false)
    private Integer totalMaterialUnits = 0;

    @Column(name = "total_paypal_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalPaypalAmount = BigDecimal.ZERO;

    public void addPaypalAmount(BigDecimal amountMad) {
        if (amountMad != null) {
            this.totalPaypalAmount = this.totalPaypalAmount.add(amountMad);
        }
    }

    public void addMaterialUnits(int units) {
        if (units > 0) {
            this.totalMaterialUnits = this.totalMaterialUnits + units;
        }
    }

    public LocalDate getSnapshotDate() { return snapshotDate; }
    public void setSnapshotDate(LocalDate snapshotDate) { this.snapshotDate = snapshotDate; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public Integer getSatisfiedNeedsCount() { return satisfiedNeedsCount; }
    public void setSatisfiedNeedsCount(Integer satisfiedNeedsCount) { this.satisfiedNeedsCount = satisfiedNeedsCount; }
    public Integer getPendingNeedsCount() { return pendingNeedsCount; }
    public void setPendingNeedsCount(Integer pendingNeedsCount) { this.pendingNeedsCount = pendingNeedsCount; }
    public Integer getTotalMaterialUnits() { return totalMaterialUnits; }
    public void setTotalMaterialUnits(Integer totalMaterialUnits) { this.totalMaterialUnits = totalMaterialUnits; }
    public BigDecimal getTotalPaypalAmount() { return totalPaypalAmount; }
    public void setTotalPaypalAmount(BigDecimal totalPaypalAmount) { this.totalPaypalAmount = totalPaypalAmount; }
}
