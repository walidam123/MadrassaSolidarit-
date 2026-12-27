package com.madrassa.donation.entity;

import com.madrassa.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Recu d'un don PayPal complete. Le PDF est genere a la demande (pdfUrl pointe vers l'endpoint de telechargement). */
@Entity
@Table(name = "receipts")
public class Receipt extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "donation_id", nullable = false, unique = true)
    private PayPalDonation donation;

    @Column(name = "receipt_number", nullable = false, unique = true, length = 40)
    private String receiptNumber;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @Column(name = "pdf_url", length = 300)
    private String pdfUrl;

    /** Numero de recu : MS-<annee>-<8 hex>. */
    public static Receipt issueFor(PayPalDonation donation) {
        Receipt r = new Receipt();
        r.donation = donation;
        r.amount = donation.getAmount();
        r.currency = donation.getCurrency();
        r.issuedAt = LocalDateTime.now();
        r.receiptNumber = "MS-" + r.issuedAt.getYear() + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return r;
    }

    public PayPalDonation getDonation() { return donation; }
    public String getReceiptNumber() { return receiptNumber; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public String getPdfUrl() { return pdfUrl; }
    public void setPdfUrl(String pdfUrl) { this.pdfUrl = pdfUrl; }
}
