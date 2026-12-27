package com.madrassa.logistics.entity;

import com.madrassa.common.entity.BaseEntity;
import com.madrassa.common.enums.CollectionStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Operation de collecte terrain (RF-22 / CU-20).
 * Regroupe un ou plusieurs dons materiels acceptes (references UUID vers donation-service).
 */
@Entity
@Table(name = "collection_operations", indexes = {
        @Index(name = "idx_collection_status", columnList = "status"),
        @Index(name = "idx_collection_date", columnList = "scheduled_date")
})
@SQLRestriction("deleted = false")
public class CollectionOperation extends BaseEntity {

    @Column(nullable = false)
    private String title;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDateTime scheduledDate;

    @Column(name = "pickup_zone", nullable = false)
    private String pickupZone;

    @Column(name = "coordinator_id", nullable = false)
    private UUID coordinatorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CollectionStatus status = CollectionStatus.PLANNED;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "collection_operation_donations",
            joinColumns = @JoinColumn(name = "collection_operation_id"))
    @Column(name = "donation_id", nullable = false)
    private Set<UUID> donationIds = new LinkedHashSet<>();

    /** RG-07 : demarre une collecte planifiee. */
    public void startCollection() {
        if (status != CollectionStatus.PLANNED) {
            throw new IllegalStateException("Seule une collecte PLANNED peut demarrer (statut actuel : " + status + ")");
        }
        this.status = CollectionStatus.IN_PROGRESS;
    }

    /** RG-07 : cloture une collecte en cours ou planifiee. */
    public void completeCollection() {
        if (status != CollectionStatus.IN_PROGRESS && status != CollectionStatus.PLANNED) {
            throw new IllegalStateException("Collecte non cloturable (statut actuel : " + status + ")");
        }
        this.status = CollectionStatus.COMPLETED;
    }

    public void cancelCollection() {
        if (status == CollectionStatus.COMPLETED) {
            throw new IllegalStateException("Impossible d'annuler une collecte deja terminee");
        }
        this.status = CollectionStatus.CANCELLED;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDateTime getScheduledDate() { return scheduledDate; }
    public void setScheduledDate(LocalDateTime scheduledDate) { this.scheduledDate = scheduledDate; }
    public String getPickupZone() { return pickupZone; }
    public void setPickupZone(String pickupZone) { this.pickupZone = pickupZone; }
    public UUID getCoordinatorId() { return coordinatorId; }
    public void setCoordinatorId(UUID coordinatorId) { this.coordinatorId = coordinatorId; }
    public CollectionStatus getStatus() { return status; }
    public void setStatus(CollectionStatus status) { this.status = status; }
    public Set<UUID> getDonationIds() { return donationIds; }
    public void setDonationIds(Set<UUID> donationIds) {
        this.donationIds = donationIds != null ? new LinkedHashSet<>(donationIds) : new LinkedHashSet<>();
    }
}
