package com.madrassa.analytics.dto;

import com.madrassa.analytics.entity.DailyMetricSnapshot;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailySnapshotResponse(
        LocalDate snapshotDate,
        String region,
        String categoryName,
        Integer satisfiedNeedsCount,
        Integer pendingNeedsCount,
        Integer totalMaterialUnits,
        BigDecimal totalPaypalAmount) {

    public static DailySnapshotResponse from(DailyMetricSnapshot s) {
        return new DailySnapshotResponse(s.getSnapshotDate(), s.getRegion(), s.getCategoryName(),
                s.getSatisfiedNeedsCount(), s.getPendingNeedsCount(), s.getTotalMaterialUnits(),
                s.getTotalPaypalAmount());
    }
}
