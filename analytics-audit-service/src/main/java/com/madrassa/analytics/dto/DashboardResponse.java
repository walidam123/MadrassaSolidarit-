package com.madrassa.analytics.dto;

import java.math.BigDecimal;
import java.util.List;

/** Tableau de bord consolide pour ADMIN et LOGISTICS (RF-26, RF-27, RF-28). */
public record DashboardResponse(
        long totalNeeds,
        long openNeeds,
        long partiallyCoveredNeeds,
        long satisfiedNeeds,
        long validatedStructures,
        long rejectedStructures,
        long completedPaypalDonations,
        long acceptedMaterialDonations,
        long confirmedDeliveries,
        long totalMaterialUnits,
        BigDecimal totalPaypalAmountMad,
        List<RegionStat> byRegion,
        List<CategoryStat> byCategory,
        List<DailySnapshotResponse> dailySnapshots,
        List<AuditLogResponse> recentAuditLogs) {

    public record RegionStat(String region, long totalNeeds, long satisfiedNeeds, long openNeeds) {
    }

    public record CategoryStat(String categoryName, long totalNeeds, long coveredUnits, BigDecimal collectedMad) {
    }
}
