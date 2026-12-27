package com.madrassa.donation.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateOrderRequest(
        /** Besoin finance ; null = don libre au fonds solidaire general. */
        UUID needId,
        @NotNull @DecimalMin("0.01") BigDecimal amount,
        @NotNull @Pattern(regexp = "(?i)EUR|USD", message = "devise supportee : EUR ou USD") String currency,
        String notes) {
}