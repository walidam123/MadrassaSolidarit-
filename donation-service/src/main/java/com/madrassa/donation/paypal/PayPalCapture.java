package com.madrassa.donation.paypal;

import java.math.BigDecimal;

/** Resultat d'une capture serveur (POST /v2/checkout/orders/{id}/capture). */
public record PayPalCapture(String orderStatus, String captureId, String captureStatus,
                            BigDecimal amount, String currency) {

    public boolean completed() {
        return "COMPLETED".equals(captureStatus);
    }
}