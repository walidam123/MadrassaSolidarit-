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

    @Column(name = "pickup_city")
    private String pickupCity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaterialDonationStatus status = MaterialDonationStatus.PROPOSED;

    /** RG-02 : la quantite acceptee ne peut jamais depasser la quantite proposee. */
    public void accept(Integer quantity) {
        if (quantity == null || quantity < 1 || quantity > proposedQuantity) {
            throw new IllegalArgumentException("La quantite acceptee doit etre comprise entre 1 et " + proposedQuantity);
        }
        this.acceptedQuantity = quantity;
        this.status = MaterialDonationStatus.ACCEPTED;
    }

    public void reject() {
        this.status = MaterialDonationStatus.REJECTED;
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
    public String getPickupCity() { return pickupCity; }
    public void setPickupCity(String pickupCity) { this.pickupCity = pickupCity; }
    public MaterialDonationStatus getStatus() { return status; }
    public void setStatus(MaterialDonationStatus status) { this.status = status; }
}
