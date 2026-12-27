package com.madrassa.analytics.service;

import com.madrassa.analytics.client.NeedStatsClient;
import com.madrassa.analytics.dto.AuditLogResponse;
import com.madrassa.analytics.dto.DailySnapshotResponse;
import com.madrassa.analytics.dto.DashboardResponse;
import com.madrassa.analytics.dto.PublicImpactSummary;
import com.madrassa.analytics.entity.DailyMetricSnapshot;
import com.madrassa.analytics.entity.StatusAuditLog;
import com.madrassa.analytics.repository.DailyMetricSnapshotRepository;
import com.madrassa.analytics.repository.StatusAuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
public class AnalyticsQueryService {

    private static final DateTimeFormatter ISO_DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final StatusAuditLogRepository auditRepository;
    private final DailyMetricSnapshotRepository snapshotRepository;
    private final NeedStatsClient needStatsClient;

    public AnalyticsQueryService(StatusAuditLogRepository auditRepository,
                                 DailyMetricSnapshotRepository snapshotRepository,
                                 NeedStatsClient needStatsClient) {
        this.auditRepository = auditRepository;
        this.snapshotRepository = snapshotRepository;
        this.needStatsClient = needStatsClient;
    }

    @Transactional(readOnly = true)
    public PublicImpactSummary getPublicSummary() {
        NeedStatsClient.NeedStatsSummary needStats = needStatsClient.getStats();
        BigDecimal snapshotMad = snapshotRepository.sumTotalPaypalAmount();
        BigDecimal totalMad = snapshotMad.compareTo(needStats.totalCollectedMad()) >= 0
                ? snapshotMad : needStats.totalCollectedMad();
        long snapshotUnits = snapshotRepository.sumTotalMaterialUnits();
        long totalUnits = Math.max(snapshotUnits, needStats.totalCoveredUnits());

        return new PublicImpactSummary(
                needStats.totalNeeds(),
                needStats.satisfiedNeeds(),
                needStats.openNeeds() + needStats.partiallyCoveredNeeds(),
                auditRepository.countByEntityTypeAndNewStatus("BENEFICIARY_STRUCTURE", "APPROVED"),
                totalUnits,
                totalMad,
                auditRepository.countByEntityTypeAndNewStatus("DISTRIBUTION", "DISTRIBUTED"));
    }

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard() {
        NeedStatsClient.NeedStatsSummary needStats = needStatsClient.getStats();
        BigDecimal snapshotMad = snapshotRepository.sumTotalPaypalAmount();
        BigDecimal totalMad = snapshotMad.compareTo(needStats.totalCollectedMad()) >= 0
                ? snapshotMad : needStats.totalCollectedMad();
        long snapshotUnits = snapshotRepository.sumTotalMaterialUnits();
        long totalUnits = Math.max(snapshotUnits, needStats.totalCoveredUnits());

        List<DailySnapshotResponse> daily = snapshotRepository.findTop30ByOrderBySnapshotDateAsc()
                .stream().map(DailySnapshotResponse::from).toList();
        List<AuditLogResponse> recent = auditRepository.findTop15ByOrderByChangedAtDesc()
                .stream().map(AuditLogResponse::from).toList();

        return new DashboardResponse(
                needStats.totalNeeds(),
                needStats.openNeeds(),
                needStats.partiallyCoveredNeeds(),
                needStats.satisfiedNeeds(),
                auditRepository.countByEntityTypeAndNewStatus("BENEFICIARY_STRUCTURE", "APPROVED"),
                auditRepository.countByEntityTypeAndNewStatus("BENEFICIARY_STRUCTURE", "REJECTED"),
                auditRepository.countByEntityTypeAndNewStatus("PAYPAL_DONATION", "COMPLETED"),
                auditRepository.countByEntityTypeAndNewStatus("MATERIAL_DONATION", "ACCEPTED"),
                auditRepository.countByEntityTypeAndNewStatus("DISTRIBUTION", "DISTRIBUTED"),
                totalUnits,
                totalMad,
                needStats.byRegion(),
                needStats.byCategory(),
                daily,
                recent);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> listAuditLogs(String entityType, UUID entityId, Pageable pageable) {
        boolean hasType = entityType != null && !entityType.isBlank();
        Page<StatusAuditLog> page;
        if (hasType && entityId != null) {
            page = auditRepository.findByEntityTypeIgnoreCaseAndEntityId(entityType.trim(), entityId, pageable);
        } else if (hasType) {
            page = auditRepository.findByEntityTypeIgnoreCase(entityType.trim(), pageable);
        } else if (entityId != null) {
            page = auditRepository.findByEntityId(entityId, pageable);
        } else {
            page = auditRepository.findAll(pageable);
        }
        return page.map(AuditLogResponse::from);
    }

    /** Export CSV UTF-8 (avec BOM pour ouverture directe dans Excel) du journal d'audit (RF-30 / CU-31). */
    @Transactional(readOnly = true)
    public byte[] exportAuditCsv() {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("id,changedAt,entityType,entityId,oldStatus,newStatus,actorId,comment\n");
        for (StatusAuditLog l : auditRepository.findAllByOrderByChangedAtDesc()) {
            sb.append(csv(l.getId()))
                    .append(',').append(csv(l.getChangedAt() != null ? l.getChangedAt().format(ISO_DT) : ""))
                    .append(',').append(csv(l.getEntityType()))
                    .append(',').append(csv(l.getEntityId()))
                    .append(',').append(csv(l.getOldStatus()))
                    .append(',').append(csv(l.getNewStatus()))
                    .append(',').append(csv(l.getActorId()))
                    .append(',').append(csv(l.getComment()))
                    .append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Export CSV des snapshots quotidiens de metriques (RF-30 / CU-31). */
    @Transactional(readOnly = true)
    public byte[] exportMetricsCsv() {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("snapshotDate,region,categoryName,satisfiedNeedsCount,pendingNeedsCount,totalMaterialUnits,totalPaypalAmountMad\n");
        for (DailyMetricSnapshot s : snapshotRepository.findAllByOrderBySnapshotDateDesc()) {
            sb.append(csv(s.getSnapshotDate()))
                    .append(',').append(csv(s.getRegion()))
                    .append(',').append(csv(s.getCategoryName()))
                    .append(',').append(s.getSatisfiedNeedsCount())
                    .append(',').append(s.getPendingNeedsCount())
                    .append(',').append(s.getTotalMaterialUnits())
                    .append(',').append(s.getTotalPaypalAmount().toPlainString())
                    .append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Echappement RFC 4180 + neutralisation d'injection de formules CSV (OWASP). */
    static String csv(Object value) {
        if (value == null) {
            return "";
        }
        String str = value.toString();
        if (!str.isEmpty() && "=+-@".indexOf(str.charAt(0)) >= 0) {
            str = "'" + str;
        }
        if (str.contains(",") || str.contains("\"") || str.contains("\n") || str.contains("\r")) {
            return "\"" + str.replace("\"", "\"\"") + "\"";
        }
        return str;
    }
}
