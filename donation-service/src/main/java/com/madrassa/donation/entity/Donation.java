package com.madrassa.donation.entity;

import com.madrassa.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

import java.util.UUID;

/**
 * Don abstrait (heritage JOINED : table "donations" + une table par sous-type).
 * donorId et needId sont des references UUID vers auth-user-service / need-service (pas de FK inter-bases).
 */
@Entity
@Table(name = "donations")
@Inheritance(strategy = InheritanceType.JOINED)
@SQLRestriction("deleted = false")
public abstract class Donation extends BaseEntity {

    @Column(name = "donor_id", nullable = false)
    private UUID donorId;

    /** Null = don libre (a affecter par le responsable / fonds solidaire general). */
    @Column(name = "need_id")
    private UUID needId;

    @Column(length = 1000)
    private String notes;

    public UUID getDonorId() { return donorId; }
    public void setDonorId(UUID donorId) { this.donorId = donorId; }
    public UUID getNeedId() { return needId; }
    public void setNeedId(UUID needId) { this.needId = needId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
