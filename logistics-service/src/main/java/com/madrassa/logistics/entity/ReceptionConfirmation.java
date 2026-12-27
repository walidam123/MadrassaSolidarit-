package com.madrassa.logistics.entity;

import com.madrassa.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Confirmation finale de reception du materiel par la structure beneficiaire (RF-24 / RG-08 / CU-17).
 */
@Entity
@Table(name = "reception_confirmations")
@SQLRestriction("deleted = false")
public class ReceptionConfirmation extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "distribution_id", nullable = false, unique = true)
    private Distribution distribution;

    @Column(name = "received_quantity", nullable = false)
    private Integer receivedQuantity;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt = LocalDateTime.now();

    @Column(length = 1000)
    private String comment;

    @Column(name = "confirmed_by_user_id", nullable = false)
    private UUID confirmedByUserId;

    public Distribution getDistribution() { return distribution; }
    public void setDistribution(Distribution distribution) { this.distribution = distribution; }
    public Integer getReceivedQuantity() { return receivedQuantity; }
    public void setReceivedQuantity(Integer receivedQuantity) { this.receivedQuantity = receivedQuantity; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime receivedAt) { this.receivedAt = receivedAt; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public UUID getConfirmedByUserId() { return confirmedByUserId; }
    public void setConfirmedByUserId(UUID confirmedByUserId) { this.confirmedByUserId = confirmedByUserId; }
}
