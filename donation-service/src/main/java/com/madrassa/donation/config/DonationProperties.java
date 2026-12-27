package com.madrassa.donation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.math.BigDecimal;

/** Regles de dons : montant minimum configurable (RF-17) et taux indicatifs vers MAD. */
@ConfigurationProperties(prefix = "donation")
public record DonationProperties(
        @DefaultValue("1") BigDecimal minAmount,
        @DefaultValue("10.80") BigDecimal rateEurMad,
        @DefaultValue("10.00") BigDecimal rateUsdMad) {

    /** @return le taux vers MAD, ou null si la devise n'est pas supportee */
    public BigDecimal rateToMad(String currency) {
        return switch (currency) {
            case "EUR" -> rateEurMad;
            case "USD" -> rateUsdMad;
            default -> null;
        };
    }
}