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

    private static final DateTimeFormatter EXCEL_DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final DateTimeFormatter EXCEL_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final char CSV_SEP = ';';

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

    /** Export CSV UTF-8 (BOM + sep=; pour ouverture en colonnes dans Excel) du journal d'audit (RF-30 / CU-31). */
    @Transactional(readOnly = true)
    public byte[] exportAuditCsv() {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("sep=;\r\n");
        sb.append("Identifiant;Date et heure;Type d'entité;Référence entité;Ancien statut;Nouveau statut;Acteur;Commentaire\r\n");
        for (StatusAuditLog l : auditRepository.findAllByOrderByChangedAtDesc()) {
            sb.append(csv(l.getId()))
                    .append(CSV_SEP).append(csv(l.getChangedAt() != null ? l.getChangedAt().format(EXCEL_DT) : ""))
                    .append(CSV_SEP).append(csv(l.getEntityType()))
                    .append(CSV_SEP).append(csv(l.getEntityId()))
                    .append(CSV_SEP).append(csv(l.getOldStatus()))
                    .append(CSV_SEP).append(csv(l.getNewStatus()))
                    .append(CSV_SEP).append(csv(l.getActorId()))
                    .append(CSV_SEP).append(csv(l.getComment()))
                    .append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Export CSV (BOM + sep=; pour ouverture en colonnes dans Excel) des snapshots quotidiens de metriques. */
    @Transactional(readOnly = true)
    public byte[] exportMetricsCsv() {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("sep=;\r\n");
        sb.append("Date;Région;Catégorie;Besoins satisfaits;Besoins en attente;Unités matérielles;Montant PayPal (MAD)\r\n");
        for (DailyMetricSnapshot s : snapshotRepository.findAllByOrderBySnapshotDateDesc()) {
            sb.append(csv(s.getSnapshotDate() != null ? s.getSnapshotDate().format(EXCEL_DATE) : ""))
                    .append(CSV_SEP).append(csv(s.getRegion()))
                    .append(CSV_SEP).append(csv(s.getCategoryName()))
                    .append(CSV_SEP).append(s.getSatisfiedNeedsCount())
                    .append(CSV_SEP).append(s.getPendingNeedsCount())
                    .append(CSV_SEP).append(s.getTotalMaterialUnits())
                    .append(CSV_SEP).append(s.getTotalPaypalAmount().toPlainString())
                    .append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Echappement RFC 4180 (separateur ;) + neutralisation d'injection de formules CSV (OWASP). */
    static String csv(Object value) {
        if (value == null) {
            return "";
        }
        String str = value.toString();
        if (!str.isEmpty() && "=+-@".indexOf(str.charAt(0)) >= 0) {
            str = "'" + str;
        }
        if (str.indexOf(CSV_SEP) >= 0 || str.contains("\"") || str.contains("\n") || str.contains("\r")) {
            return "\"" + str.replace("\"", "\"\"") + "\"";
        }
        return str;
    }
}
