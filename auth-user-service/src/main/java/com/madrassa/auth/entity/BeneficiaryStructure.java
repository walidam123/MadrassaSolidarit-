package com.madrassa.auth.entity;

import com.madrassa.common.entity.BaseEntity;
import com.madrassa.common.enums.StructureType;
import com.madrassa.common.enums.ValidationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

/** Ecole ou association beneficiaire, soumise a validation par un administrateur (RF-04). */
@Entity
@Table(name = "beneficiary_structures", indexes = @Index(name = "idx_structure_status", columnList = "validation_status"))
@SQLRestriction("deleted = false")
public class BeneficiaryStructure extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StructureType type;

    private String region;
    private String province;
    private String city;
    private String address;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "document_url", length = 500)
    private String documentUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "validation_status", nullable = false, length = 20)
    private ValidationStatus validationStatus = ValidationStatus.PENDING;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(length = 2000)
    private String description;

    /** Revalidation : la structure repasse en attente de controle administratif. */
    public void markPending() {
        this.validationStatus = ValidationStatus.PENDING;
        this.rejectionReason = null;
    }

    /** Regle metier : approuve la structure et efface un eventuel ancien motif de rejet. */
    public void approve() {
        this.validationStatus = ValidationStatus.APPROVED;
        this.rejectionReason = null;
    }

    /** Regle metier : rejette la structure avec un motif. */
    public void reject(String reason) {
        this.validationStatus = ValidationStatus.REJECTED;
        this.rejectionReason = reason;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public StructureType getType() { return type; }
    public void setType(StructureType type) { this.type = type; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public String getProvince() { return province; }
    public void setProvince(String province) { this.province = province; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public String getDocumentUrl() { return documentUrl; }
    public void setDocumentUrl(String documentUrl) { this.documentUrl = documentUrl; }
    public ValidationStatus getValidationStatus() { return validationStatus; }
    public void setValidationStatus(ValidationStatus validationStatus) { this.validationStatus = validationStatus; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
}
