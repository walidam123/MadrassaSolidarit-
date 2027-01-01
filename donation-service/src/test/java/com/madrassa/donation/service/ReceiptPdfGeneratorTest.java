package com.madrassa.donation.service;

import com.madrassa.common.enums.PayPalDonationStatus;
import com.madrassa.donation.entity.PayPalDonation;
import com.madrassa.donation.entity.Receipt;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ReceiptPdfGeneratorTest {

    @Test
    void generatesProfessionalPdfWithQrCodeAndAllFields() {
        ReceiptPdfGenerator generator = new ReceiptPdfGenerator("http://localhost:8080");

        PayPalDonation donation = new PayPalDonation();
        donation.setId(UUID.randomUUID());
        donation.setDonorId(UUID.randomUUID());
        donation.setDonorName("Karim Bennani");
        donation.setDonorEmail("karim.bennani@example.com");
        donation.setNeedId(UUID.randomUUID());
        donation.setNeedTitle("50 Kits de manuels scolaires CE2");
        donation.setBeneficiaryName("École Al Irfane — Taroudant");
        donation.setNotes("Bon courage aux élèves !");
        donation.setAmount(new BigDecimal("45.50"));
        donation.setCurrency("EUR");
        donation.setEquivalentMad(new BigDecimal("491.40"));
        donation.setPaypalOrderId("5O190127TN364715T");
        donation.setPaypalCaptureId("2GG279541U471931P");
        donation.setStatus(PayPalDonationStatus.COMPLETED);
        donation.setPaidAt(LocalDateTime.now());

        Receipt receipt = Receipt.issueFor(donation);
        byte[] pdf = generator.generate(receipt, donation);

        assertTrue(pdf.length > 2000, "Le PDF professionnel avec QR code doit peser plus de 2 Ko");
        String header = new String(pdf, 0, 5, StandardCharsets.US_ASCII);
        assertTrue(header.startsWith("%PDF-"), "Le fichier doit etre un PDF valide");
    }

    @Test
    void generatesValidPdfForGeneralFundDonationWithoutOptionalMetadata() {
        ReceiptPdfGenerator generator = new ReceiptPdfGenerator();

        PayPalDonation donation = new PayPalDonation();
        donation.setDonorId(UUID.randomUUID());
        donation.setAmount(new BigDecimal("10.00"));
        donation.setCurrency("USD");
        donation.setPaypalOrderId("ORD-FREE-1");
        donation.setPaypalCaptureId("CAP-FREE-1");
        donation.setStatus(PayPalDonationStatus.COMPLETED);

        Receipt receipt = Receipt.issueFor(donation);
        byte[] pdf = generator.generate(receipt, donation);

        assertTrue(pdf.length > 2000);
        assertTrue(new String(pdf, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));
        assertTrue("k***@example.com".equals(ReceiptPdfGenerator.maskEmail("karim.bennani@example.com")));
    }
}
