package com.madrassa.need.dto;

import java.math.BigDecimal;
import java.util.List;

/** Synthese statistique en temps reel des besoins (consommee par analytics-audit-service et l'UI). */
public record NeedStatsResponse(
        long totalNeeds,
        long openNeeds,
        long partiallyCoveredNeeds,
        long satisfiedNeeds,
        long totalCoveredUnits,
        BigDecimal totalCollectedMad,
        List<RegionStat> byRegion,
        List<CategoryStat> byCategory) {

    public record RegionStat(String region, long totalNeeds, long satisfiedNeeds, long openNeeds) {
    }

    public record CategoryStat(String categoryName, long totalNeeds, long coveredUnits, BigDecimal collectedMad) {
    }
}
