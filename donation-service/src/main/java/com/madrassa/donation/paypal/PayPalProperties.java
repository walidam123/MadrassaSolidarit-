package com.madrassa.donation.paypal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Configuration PayPal injectee par variables d'environnement (jamais de secret dans Git). */
@ConfigurationProperties(prefix = "paypal")
public record PayPalProperties(
        String clientId,
        String clientSecret,
        @DefaultValue("sandbox") String mode,
        String webhookId) {

    public String baseUrl() {
        return "live".equalsIgnoreCase(mode) ? "https://api-m.paypal.com" : "https://api-m.sandbox.paypal.com";
    }

    public boolean isConfigured() {
        return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
    }
}