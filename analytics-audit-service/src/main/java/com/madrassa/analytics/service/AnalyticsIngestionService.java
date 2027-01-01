package com.madrassa.analytics.service;

import com.madrassa.analytics.entity.DailyMetricSnapshot;
import com.madrassa.analytics.entity.ProcessedEvent;
import com.madrassa.analytics.entity.StatusAuditLog;
import com.madrassa.analytics.repository.DailyMetricSnapshotRepository;
import com.madrassa.analytics.repository.ProcessedEventRepository;
import com.madrassa.analytics.repository.StatusAuditLogRepository;
import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.common.event.MaterialDonationUpdatedEvent;
import com.madrassa.common.event.PayPalDonationCompletedEvent;
import com.madrassa.common.event.StructureValidatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Ingestion asynchrone et idempotente des 4 topics Kafka :
 * alimente le journal d'audit immuable (StatusAuditLog), les snapshots quotidiens (DailyMetricSnapshot)
 * et trace les notifications email.
 */
@Service
public class AnalyticsIngestionService {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsIngestionService.class);

    private final StatusAuditLogRepository auditRepository;
    private final DailyMetricSnapshotRepository snapshotRepository;
    private final ProcessedEventRepository processedEventRepository;

    public AnalyticsIngestionService(StatusAuditLogRepository auditRepository,
                                     DailyMetricSnapshotRepository snapshotRepository,
                                     ProcessedEventRepository processedEventRepository) {
        this.auditRepository = auditRepository;
        this.snapshotRepository = snapshotRepository;
        this.processedEventRepository = processedEventRepository;
    }

    @Transactional
    public void onStructureValidated(StructureValidatedEvent event) {
        if (alreadyProcessed(event.eventId())) {
            return;
        }
        String comment = "Structure \"" + event.structureName() + "\" " + event.status()
                + (event.rejectionReason() != null && !event.rejectionReason().isBlank()
                ? " (motif : " + event.rejectionReason() + ")" : "");
        recordAudit("BENEFICIARY_STRUCTURE", event.structureId(), "PENDING", event.status().name(),
                event.adminId(), event.occurredAt(), comment);
        log.info("[Notification Email] Destinataire={} | Statut structure {}={}",
                event.contactEmail(), event.structureName(), event.status());
        markProcessed(event.eventId());
    }

    @Transactional
    public void onPayPalDonationCompleted(PayPalDonationCompletedEvent event) {
        if (alreadyProcessed(event.eventId())) {
            return;
        }
        BigDecimal mad = event.equivalentMad() != null ? event.equivalentMad() : event.amount();
        String comment = "Don PayPal " + event.amount() + " " + event.currency()
                + " (~" + mad + " MAD), commande " + event.paypalOrderId();
        recordAudit("PAYPAL_DONATION", event.donationId(), "INITIATED", "COMPLETED",
                event.donorId(), event.paidAt(), comment);

        LocalDate date = event.paidAt() != null ? event.paidAt().toLocalDate() : LocalDate.now();
        DailyMetricSnapshot snapshot = getOrCreateSnapshot(date, "GLOBAL", "ALL");
        snapshot.addPaypalAmount(mad);
        snapshotRepository.save(snapshot);

        log.info("[Notification Email] Recu {} genere pour le don PayPal {} ({} {})",
                event.receiptId(), event.donationId(), event.amount(), event.currency());
        markProcessed(event.eventId());
    }

    @Transactional
    public void onMaterialDonationUpdated(MaterialDonationUpdatedEvent event) {
        if (alreadyProcessed(event.eventId())) {
            return;
        }
        String oldStatus = event.oldStatus() != null ? event.oldStatus().name() : null;
        String comment = "Don materiel : qte proposee=" + event.proposedQuantity()
                + (event.acceptedQuantity() != null ? ", qte acceptee=" + event.acceptedQuantity() : "");
        recordAudit("MATERIAL_DONATION", event.donationId(), oldStatus, event.newStatus().name(),
                event.actorId(), event.occurredAt(), comment);

        if (event.newStatus() == MaterialDonationStatus.ACCEPTED
                && (event.oldStatus() == null || event.oldStatus() == MaterialDonationStatus.PROPOSED)
                && event.acceptedQuantity() != null && event.acceptedQuantity() > 0) {
            LocalDate date = event.occurredAt() != null ? event.occurredAt().toLocalDate() : LocalDate.now();
            DailyMetricSnapshot snapshot = getOrCreateSnapshot(date, "GLOBAL", "ALL");
            snapshot.addMaterialUnits(event.acceptedQuantity());
            snapshotRepository.save(snapshot);
        }
        markProcessed(event.eventId());
    }

    @Transactional
    public void onDeliveryConfirmed(DeliveryConfirmedEvent event) {
        if (alreadyProcessed(event.eventId())) {
            return;
        }
        String comment = "Reception confirmee : " + event.receivedQuantity() + " unite(s)"
                + (event.comment() != null && !event.comment().isBlank() ? " - " + event.comment() : "");
        recordAudit("DISTRIBUTION", event.distributionId(), "IN_DELIVERY", "DISTRIBUTED",
                event.confirmedByUserId(), event.receivedAt(), comment);
        markProcessed(event.eventId());
    }

    private void recordAudit(String entityType, UUID entityId, String oldStatus, String newStatus,
                             UUID actorId, LocalDateTime changedAt, String comment) {
        StatusAuditLog audit = new StatusAuditLog();
        audit.setEntityType(entityType);
        audit.setEntityId(entityId);
        audit.setOldStatus(oldStatus);
        audit.setNewStatus(newStatus);
        audit.setActorId(actorId);
        audit.setChangedAt(changedAt != null ? changedAt : LocalDateTime.now());
        audit.setComment(comment);
        auditRepository.save(audit);
    }

    private DailyMetricSnapshot getOrCreateSnapshot(LocalDate date, String region, String category) {
        return snapshotRepository.findForUpdate(date, region, category).orElseGet(() -> {
            DailyMetricSnapshot s = new DailyMetricSnapshot();
            s.setSnapshotDate(date);
            s.setRegion(region);
            s.setCategoryName(category);
            return s;
        });
    }

    private boolean alreadyProcessed(UUID eventId) {
        if (eventId != null && processedEventRepository.existsById(eventId)) {
            log.info("Evenement {} deja traite par analytics-audit-service, ignore", eventId);
            return true;
        }
        return false;
    }

    private void markProcessed(UUID eventId) {
        if (eventId != null) {
            processedEventRepository.save(new ProcessedEvent(eventId));
        }
    }
}
