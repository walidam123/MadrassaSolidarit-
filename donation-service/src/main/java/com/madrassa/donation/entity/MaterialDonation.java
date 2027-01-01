package com.madrassa.donation.entity;

import com.madrassa.common.enums.ItemCondition;
import com.madrassa.common.enums.MaterialDonationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "material_donations")
public class MaterialDonation extends Donation {

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(nullable = false, length = 1000)
    private String description;

    // "condition" est un mot reserve SQL
    @Enumerated(EnumType.STRING)
    @Column(name = "item_condition", nullable = false, length = 20)
    private ItemCondition condition;

    @Column(name = "proposed_quantity", nullable = false)
    private Integer proposedQuantity;

    @Column(name = "accepted_quantity")
    private Integer acceptedQuantity;

    @Column(name = "allocated_quantity")
    private Integer allocatedQuantity = 0;

    @Column(name = "delivered_quantity")
    private Integer deliveredQuantity = 0;

    @Column(name = "pickup_city")
    private String pickupCity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaterialDonationStatus status = MaterialDonationStatus.PROPOSED;

    /** RG-02 : la quantite acceptee ne peut jamais depasser la quantite proposee. */
    public void accept(Integer quantity) {
        if (quantity == null || quantity < 1 || quantity > proposedQuantity) {
            throw new IllegalArgumentException("La quantité acceptée doit être comprise entre 1 et " + proposedQuantity + ".");
        }
        this.acceptedQuantity = quantity;
        this.allocatedQuantity = 0;
        this.deliveredQuantity = 0;
        this.status = MaterialDonationStatus.ACCEPTED;
    }

    public void reject() {
        this.status = MaterialDonationStatus.REJECTED;
    }

    public int safeAllocatedQuantity() {
        return allocatedQuantity != null ? allocatedQuantity : 0;
    }

    public int safeDeliveredQuantity() {
        return deliveredQuantity != null ? deliveredQuantity : 0;
    }

    /** Stock restant disponible pour affectation a une ecole. */
    public int remainingQuantity() {
        if (acceptedQuantity == null) {
            return 0;
        }
        return Math.max(0, acceptedQuantity - safeAllocatedQuantity());
    }

    /** Deduit une quantite allouee du stock disponible (uniquement sur un don COLLECTED). */
    public void allocate(int quantity) {
        if (status != MaterialDonationStatus.COLLECTED) {
            throw new IllegalStateException("Ce don doit être collecté avant de pouvoir être affecté.");
        }
        int remaining = remainingQuantity();
        if (quantity < 1 || quantity > remaining) {
            throw new IllegalArgumentException(
                    "Quantité insuffisante : il ne reste que " + remaining + " unité(s) disponible(s) sur ce don.");
        }
        this.allocatedQuantity = safeAllocatedQuantity() + quantity;
    }

    /** Annule une allocation (compensation Saga si l'enregistrement de la distribution echoue). */
    public void deallocate(int quantity) {
        if (quantity < 1) {
            return;
        }
        this.allocatedQuantity = Math.max(0, safeAllocatedQuantity() - quantity);
    }

    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID categoryId) { this.categoryId = categoryId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public ItemCondition getCondition() { return condition; }
    public void setCondition(ItemCondition condition) { this.condition = condition; }
    public Integer getProposedQuantity() { return proposedQuantity; }
    public void setProposedQuantity(Integer proposedQuantity) { this.proposedQuantity = proposedQuantity; }
    public Integer getAcceptedQuantity() { return acceptedQuantity; }
    public void setAcceptedQuantity(Integer acceptedQuantity) { this.acceptedQuantity = acceptedQuantity; }
    public Integer getAllocatedQuantity() { return safeAllocatedQuantity(); }
    public void setAllocatedQuantity(Integer allocatedQuantity) { this.allocatedQuantity = allocatedQuantity != null ? allocatedQuantity : 0; }
    public Integer getDeliveredQuantity() { return safeDeliveredQuantity(); }
    public void setDeliveredQuantity(Integer deliveredQuantity) { this.deliveredQuantity = deliveredQuantity != null ? deliveredQuantity : 0; }
    public String getPickupCity() { return pickupCity; }
    public void setPickupCity(String pickupCity) { this.pickupCity = pickupCity; }
    public MaterialDonationStatus getStatus() { return status; }
    public void setStatus(MaterialDonationStatus status) { this.status = status; }
}
