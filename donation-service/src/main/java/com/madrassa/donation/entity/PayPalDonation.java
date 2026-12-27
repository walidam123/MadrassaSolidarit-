package com.madrassa.donation.entity;

import com.madrassa.common.enums.PayPalDonationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Don financier PayPal. La contrainte UNIQUE sur paypal_order_id garantit qu'une commande
 * ne peut jamais etre creditee deux fois (RG-05).
 */
@Entity
@Table(name = "paypal_donations")
public class PayPalDonation extends Donation {

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "equivalent_mad", precision = 14, scale = 2)
    private BigDecimal equivalentMad;

    @Column(name = "paypal_order_id", nullable = false, unique = true, length = 64)
    private String paypalOrderId;

    @Column(name = "paypal_capture_id", length = 64)
    private String paypalCaptureId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PayPalDonationStatus status = PayPalDonationStatus.INITIATED;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "donor_name", length = 160)
    private String donorName;

    @Column(name = "donor_email", length = 190)
    private String donorEmail;

    @Column(name = "need_title", length = 255)
    private String needTitle;

    @Column(name = "beneficiary_name", length = 200)
    private String beneficiaryName;

    public void markCompleted(String captureId) {
        this.paypalCaptureId = captureId;
        this.status = PayPalDonationStatus.COMPLETED;
        this.paidAt = LocalDateTime.now();
    }

    public void markRefunded() {
        this.status = PayPalDonationStatus.REFUNDED;
    }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getEquivalentMad() { return equivalentMad; }
    public void setEquivalentMad(BigDecimal equivalentMad) { this.equivalentMad = equivalentMad; }
    public String getPaypalOrderId() { return paypalOrderId; }
    public void setPaypalOrderId(String paypalOrderId) { this.paypalOrderId = paypalOrderId; }
    public String getPaypalCaptureId() { return paypalCaptureId; }
    public void setPaypalCaptureId(String paypalCaptureId) { this.paypalCaptureId = paypalCaptureId; }
    public PayPalDonationStatus getStatus() { return status; }
    public void setStatus(PayPalDonationStatus status) { this.status = status; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }
    public String getDonorName() { return donorName; }
    public void setDonorName(String donorName) { this.donorName = donorName; }
    public String getDonorEmail() { return donorEmail; }
    public void setDonorEmail(String donorEmail) { this.donorEmail = donorEmail; }
    public String getNeedTitle() { return needTitle; }
    public void setNeedTitle(String needTitle) { this.needTitle = needTitle; }
    public String getBeneficiaryName() { return beneficiaryName; }
    public void setBeneficiaryName(String beneficiaryName) { this.beneficiaryName = beneficiaryName; }
}
