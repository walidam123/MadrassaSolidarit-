package com.madrassa.analytics.service;

import com.madrassa.analytics.entity.DailyMetricSnapshot;
import com.madrassa.analytics.entity.StatusAuditLog;
import com.madrassa.analytics.repository.DailyMetricSnapshotRepository;
import com.madrassa.analytics.repository.ProcessedEventRepository;
import com.madrassa.analytics.repository.StatusAuditLogRepository;
import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.common.enums.ValidationStatus;
import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.common.event.MaterialDonationUpdatedEvent;
import com.madrassa.common.event.PayPalDonationCompletedEvent;
import com.madrassa.common.event.StructureValidatedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsIngestionServiceTest {

    @Mock
    private StatusAuditLogRepository auditRepository;
    @Mock
    private DailyMetricSnapshotRepository snapshotRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;

    @InjectMocks
    private AnalyticsIngestionService service;

    @Test
    void onStructureValidated_recordsImmutableAudit() {
        UUID eventId = UUID.randomUUID();
        UUID structureId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();

        service.onStructureValidated(new StructureValidatedEvent(
                eventId, structureId, UUID.randomUUID(), "Ecole Atlas", "ecole@atlas.ma",
                ValidationStatus.APPROVED, null, adminId, LocalDateTime.now()));

        ArgumentCaptor<StatusAuditLog> captor = ArgumentCaptor.forClass(StatusAuditLog.class);
        verify(auditRepository).save(captor.capture());
        assertEquals("BENEFICIARY_STRUCTURE", captor.getValue().getEntityType());
        assertEquals(structureId, captor.getValue().getEntityId());
        assertEquals("PENDING", captor.getValue().getOldStatus());
        assertEquals("APPROVED", captor.getValue().getNewStatus());
        assertEquals(adminId, captor.getValue().getActorId());
    }

    @Test
    void onPayPalDonationCompleted_recordsAudit_andUpdatesDailySnapshot() {
        LocalDateTime paidAt = LocalDateTime.of(2026, 12, 18, 10, 30);
        when(snapshotRepository.findForUpdate(eq(LocalDate.of(2026, 12, 18)), eq("GLOBAL"), eq("ALL")))
                .thenReturn(Optional.empty());

        service.onPayPalDonationCompleted(new PayPalDonationCompletedEvent(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("25.00"), "EUR", new BigDecimal("270.00"),
                "ORD-1", "CAP-1", UUID.randomUUID(), paidAt));

        verify(auditRepository).save(any(StatusAuditLog.class));
        ArgumentCaptor<DailyMetricSnapshot> snapCaptor = ArgumentCaptor.forClass(DailyMetricSnapshot.class);
        verify(snapshotRepository).save(snapCaptor.capture());
        assertEquals(new BigDecimal("270.00"), snapCaptor.getValue().getTotalPaypalAmount());
    }

    @Test
    void onMaterialDonationUpdated_whenAccepted_incrementsMaterialUnits() {
        LocalDateTime now = LocalDateTime.now();
        DailyMetricSnapshot existing = new DailyMetricSnapshot();
        existing.setSnapshotDate(now.toLocalDate());
        existing.setTotalMaterialUnits(10);
        when(snapshotRepository.findForUpdate(eq(now.toLocalDate()), eq("GLOBAL"), eq("ALL")))
                .thenReturn(Optional.of(existing));

        service.onMaterialDonationUpdated(new MaterialDonationUpdatedEvent(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), 20, 15, MaterialDonationStatus.PROPOSED,
                MaterialDonationStatus.ACCEPTED, UUID.randomUUID(), now));

        verify(auditRepository).save(any(StatusAuditLog.class));
        assertEquals(25, existing.getTotalMaterialUnits());
        verify(snapshotRepository).save(existing);
    }

    @Test
    void onDeliveryConfirmed_recordsDistributionAudit() {
        UUID distId = UUID.randomUUID();
        service.onDeliveryConfirmed(new DeliveryConfirmedEvent(
                UUID.randomUUID(), distId, UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), 12, UUID.randomUUID(), "Tout est bien arrive", LocalDateTime.now()));

        ArgumentCaptor<StatusAuditLog> captor = ArgumentCaptor.forClass(StatusAuditLog.class);
        verify(auditRepository).save(captor.capture());
        assertEquals("DISTRIBUTION", captor.getValue().getEntityType());
        assertEquals("DISTRIBUTED", captor.getValue().getNewStatus());
        assertEquals(distId, captor.getValue().getEntityId());
    }

    @Test
    void duplicateEvent_isIgnored() {
        UUID eventId = UUID.randomUUID();
        when(processedEventRepository.existsById(eventId)).thenReturn(true);

        service.onDeliveryConfirmed(new DeliveryConfirmedEvent(
                eventId, UUID.randomUUID(), UUID.randomUUID(), null,
                UUID.randomUUID(), 5, UUID.randomUUID(), null, LocalDateTime.now()));

        verify(auditRepository, never()).save(any());
        verify(processedEventRepository, never()).save(any());
    }
}
