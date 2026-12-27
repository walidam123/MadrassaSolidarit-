package com.madrassa.analytics.dto;

import java.math.BigDecimal;

/** Chiffres cles publics d'impact affiches aux visiteurs (CU-03). */
public record PublicImpactSummary(
        long totalNeeds,
        long satisfiedNeeds,
        long openNeeds,
        long validatedStructures,
        long totalMaterialUnits,
        BigDecimal totalPaypalAmountMad,
        long confirmedDeliveries) {
}
