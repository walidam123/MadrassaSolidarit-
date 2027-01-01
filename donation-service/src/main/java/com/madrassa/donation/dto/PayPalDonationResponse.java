package com.madrassa.donation.dto;

import com.madrassa.common.enums.PayPalDonationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record PayPalDonationResponse(
        UUID id,
        String orderId,
        String captureId,
        PayPalDonationStatus status,
        BigDecimal amount,
        String currency,
        BigDecimal equivalentMad,
        LocalDateTime paidAt,
        LocalDateTime createdAt,
        UUID donorId,
        String donorName,
        String donorEmail,
        UUID needId,
        String needTitle,
        String beneficiaryName,
        String notes,
        UUID receiptId,
        String receiptNumber,
        String receiptUrl) {
}
