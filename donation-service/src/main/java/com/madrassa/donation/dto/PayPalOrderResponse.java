package com.madrassa.donation.dto;

import com.madrassa.common.enums.PayPalDonationStatus;

import java.math.BigDecimal;
import java.util.UUID;

/** Reponse a la creation de commande : orderId a donner au bouton PayPal (@paypal/react-paypal-js). */
public record PayPalOrderResponse(
        UUID donationId, String orderId, PayPalDonationStatus status,
        BigDecimal amount, String currency, BigDecimal equivalentMad) {
}