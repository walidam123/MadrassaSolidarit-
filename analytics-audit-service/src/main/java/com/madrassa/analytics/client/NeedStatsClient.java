package com.madrassa.analytics.client;

import com.madrassa.analytics.dto.DashboardResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.math.BigDecimal;
import java.util.List;

/** Recupere les statistiques temps reel des besoins aupres de need-service (endpoint public, avec fallback). */
@FeignClient(name = "need-service", fallbackFactory = NeedStatsClientFallbackFactory.class)
public interface NeedStatsClient {

    record NeedStatsSummary(
            long totalNeeds,
            long openNeeds,
            long partiallyCoveredNeeds,
            long satisfiedNeeds,
            long totalCoveredUnits,
            BigDecimal totalCollectedMad,
            List<DashboardResponse.RegionStat> byRegion,
            List<DashboardResponse.CategoryStat> byCategory) {

        public static NeedStatsSummary empty() {
            return new NeedStatsSummary(0, 0, 0, 0, 0, BigDecimal.ZERO, List.of(), List.of());
        }
    }

    @GetMapping("/api/needs/stats")
    NeedStatsSummary getStats();
}
