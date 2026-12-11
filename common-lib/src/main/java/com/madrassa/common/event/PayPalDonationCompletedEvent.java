package com.madrassa.common.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Topic {@code donation.paypal.completed} : donation-service -> need-service, analytics-audit-service. */
public record PayPalDonationCompletedEvent(
        UUID eventId,
        UUID donationId,
        UUID donorId,
        UUID needId,
        BigDecimal amount,
        String currency,
        BigDecimal equivalentMad,
        String paypalOrderId,
        String paypalCaptureId,
        UUID receiptId,
        LocalDateTime paidAt) {
}
