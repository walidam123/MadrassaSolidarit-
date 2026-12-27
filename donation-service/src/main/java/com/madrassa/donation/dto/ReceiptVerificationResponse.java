package com.madrassa.donation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Reponse publique de verification d'un recu scanne via QR code (sans exposer l'email prive du donateur). */
public record ReceiptVerificationResponse(
        boolean valid,
        String receiptNumber,
        LocalDateTime issuedAt,
        BigDecimal amount,
        String currency,
        BigDecimal equivalentMad,
        String amountInWords,
        String donorInitials,
        String destination,
        String paypalCaptureRef,
        String status) {
}
