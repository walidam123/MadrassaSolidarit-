package com.madrassa.analytics.service;

import com.madrassa.analytics.client.NeedStatsClient;
import com.madrassa.analytics.dto.DashboardResponse;
import com.madrassa.analytics.entity.DailyMetricSnapshot;
import com.madrassa.analytics.entity.StatusAuditLog;
import com.madrassa.analytics.repository.DailyMetricSnapshotRepository;
import com.madrassa.analytics.repository.StatusAuditLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsQueryServiceTest {

    @Mock
    private StatusAuditLogRepository auditRepository;
    @Mock
    private DailyMetricSnapshotRepository snapshotRepository;
    @Mock
    private NeedStatsClient needStatsClient;

    @InjectMocks
    private AnalyticsQueryService service;

    @Test
    void getDashboard_aggregatesSnapshotsAuditsAndNeedStats() {
        when(needStatsClient.getStats()).thenReturn(new NeedStatsClient.NeedStatsSummary(
                8, 4, 2, 2, 60, new BigDecimal("1200.00"),
                List.of(new DashboardResponse.RegionStat("Souss-Massa", 5, 2, 3)),
                List.of(new DashboardResponse.CategoryStat("Livres", 4, 40, new BigDecimal("800.00")))));
        when(snapshotRepository.sumTotalPaypalAmount()).thenReturn(new BigDecimal("1500.00"));
        when(snapshotRepository.sumTotalMaterialUnits()).thenReturn(75L);
        when(snapshotRepository.findTop30ByOrderBySnapshotDateAsc()).thenReturn(List.of());
        when(auditRepository.findTop15ByOrderByChangedAtDesc()).thenReturn(List.of());
        when(auditRepository.countByEntityTypeAndNewStatus("BENEFICIARY_STRUCTURE", "APPROVED")).thenReturn(3L);
        when(auditRepository.countByEntityTypeAndNewStatus("BENEFICIARY_STRUCTURE", "REJECTED")).thenReturn(1L);
        when(auditRepository.countByEntityTypeAndNewStatus("PAYPAL_DONATION", "COMPLETED")).thenReturn(5L);
        when(auditRepository.countByEntityTypeAndNewStatus("MATERIAL_DONATION", "ACCEPTED")).thenReturn(4L);
        when(auditRepository.countByEntityTypeAndNewStatus("DISTRIBUTION", "DISTRIBUTED")).thenReturn(2L);

        DashboardResponse dash = service.getDashboard();

        assertEquals(8, dash.totalNeeds());
        assertEquals(new BigDecimal("1500.00"), dash.totalPaypalAmountMad());
        assertEquals(75L, dash.totalMaterialUnits());
        assertEquals(3L, dash.validatedStructures());
        assertEquals(1, dash.byRegion().size());
        assertEquals(1, dash.byCategory().size());
    }

    @Test
    void exportAuditCsv_addsUtf8Bom_usesSemicolonColumns_andNeutralizesFormulaInjection() {
        StatusAuditLog log = new StatusAuditLog();
        log.setId(UUID.randomUUID());
        log.setEntityType("MATERIAL_DONATION");
        log.setEntityId(UUID.randomUUID());
        log.setOldStatus("PROPOSED");
        log.setNewStatus("ACCEPTED");
        log.setChangedAt(LocalDateTime.of(2026, 12, 18, 12, 0));
        log.setComment("=CMD|' /C calc'!A0; note \"test\"");
        when(auditRepository.findAllByOrderByChangedAtDesc()).thenReturn(List.of(log));

        String csv = new String(service.exportAuditCsv(), StandardCharsets.UTF_8);

        assertTrue(csv.startsWith("\uFEFFsep=;\r\nIdentifiant;Date et heure;Type d'entité;Référence entité;Ancien statut;Nouveau statut;Acteur;Commentaire\r\n"));
        assertTrue(csv.contains("18/12/2026 12:00:00"));
        assertTrue(csv.contains("\"'=CMD|' /C calc'!A0; note \"\"test\"\"\""));
    }

    @Test
    void exportMetricsCsv_rendersSnapshotRowsInSemicolonColumns() {
        DailyMetricSnapshot s = new DailyMetricSnapshot();
        s.setSnapshotDate(LocalDate.of(2026, 12, 18));
        s.setRegion("GLOBAL");
        s.setCategoryName("ALL");
        s.setTotalMaterialUnits(30);
        s.setTotalPaypalAmount(new BigDecimal("540.00"));
        when(snapshotRepository.findAllByOrderBySnapshotDateDesc()).thenReturn(List.of(s));

        String csv = new String(service.exportMetricsCsv(), StandardCharsets.UTF_8);

        assertTrue(csv.startsWith("\uFEFFsep=;\r\nDate;Région;Catégorie;"));
        assertTrue(csv.contains("18/12/2026;GLOBAL;ALL;0;0;30;540.00"));
    }
}
