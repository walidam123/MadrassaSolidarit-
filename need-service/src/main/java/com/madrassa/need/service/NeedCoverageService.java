package com.madrassa.need.service;

import com.madrassa.common.enums.MaterialDonationStatus;
import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.common.event.MaterialDonationUpdatedEvent;
import com.madrassa.common.event.PayPalDonationCompletedEvent;
import com.madrassa.need.entity.Need;
import com.madrassa.need.entity.ProcessedEvent;
import com.madrassa.need.repository.NeedRepository;
import com.madrassa.need.repository.ProcessedEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/**
 * Applique les evenements Kafka a la couverture des besoins.
 * Idempotent (table processed_events) et protege contre les mises a jour concurrentes (verrou pessimiste).
 */
@Service
public class NeedCoverageService {

    private static final Logger log = LoggerFactory.getLogger(NeedCoverageService.class);

    private final NeedRepository needRepository;
    private final ProcessedEventRepository processedEventRepository;

    public NeedCoverageService(NeedRepository needRepository, ProcessedEventRepository processedEventRepository) {
        this.needRepository = needRepository;
        this.processedEventRepository = processedEventRepository;
    }

    /** donation.paypal.completed : incremente collectedAmount (en MAD) et recalcule le statut. */
    @Transactional
    public void onPayPalDonationCompleted(PayPalDonationCompletedEvent event) {
        if (event.needId() == null || alreadyProcessed(event.eventId())) {
            return; // don libre (fonds solidaire general) ou evenement deja traite
        }
        lockNeed(event.needId(), event.eventId()).ifPresent(need -> {
            BigDecimal amountMad = event.equivalentMad() != null ? event.equivalentMad() : event.amount();
            need.addCollectedAmount(amountMad);
            need.updateCoverage();
            needRepository.save(need);
            log.info("Besoin {} : +{} MAD collectes, statut {}", need.getId(), amountMad, need.getStatus());
        });
        markProcessed(event.eventId());
    }

    /** donation.material.updated : a l'acceptation initiale (PROPOSED -> ACCEPTED), ajoute acceptedQuantity a coveredQuantity. */
    @Transactional
    public void onMaterialDonationUpdated(MaterialDonationUpdatedEvent event) {
        if (event.needId() == null || event.newStatus() != MaterialDonationStatus.ACCEPTED
                || (event.oldStatus() != null && event.oldStatus() != MaterialDonationStatus.PROPOSED)
                || event.acceptedQuantity() == null || event.acceptedQuantity() <= 0
                || alreadyProcessed(event.eventId())) {
            return;
        }
        lockNeed(event.needId(), event.eventId()).ifPresent(need -> {
            need.addCoveredQuantity(event.acceptedQuantity());
            need.updateCoverage();
            needRepository.save(need);
            log.info("Besoin {} : +{} unites couvertes, statut {}", need.getId(), event.acceptedQuantity(),
                    need.getStatus());
        });
        markProcessed(event.eventId());
        if (event.donationId() != null) {
            markProcessed(contributionKey(event.needId(), event.donationId()));
        }
    }

    /**
     * logistics.delivery.confirmed : actualise la couverture si un don libre ou un lot acquis via fonds PayPal
     * (non encore comptabilise sur ce besoin a l'acceptation) vient d'etre livre et confirme.
     */
    @Transactional
    public void onDeliveryConfirmed(DeliveryConfirmedEvent event) {
        if (event.needId() == null || event.receivedQuantity() == null || event.receivedQuantity() <= 0
                || alreadyProcessed(event.eventId())) {
            return;
        }
        UUID contribKey = event.donationId() != null ? contributionKey(event.needId(), event.donationId()) : null;
        if (contribKey == null || !processedEventRepository.existsById(contribKey)) {
            lockNeed(event.needId(), event.eventId()).ifPresent(need -> {
                need.addCoveredQuantity(event.receivedQuantity());
                need.updateCoverage();
                needRepository.save(need);
                log.info("Besoin {} (reception confirmee) : +{} unites, statut {}",
                        need.getId(), event.receivedQuantity(), need.getStatus());
            });
            if (contribKey != null) {
                markProcessed(contribKey);
            }
        }
        markProcessed(event.eventId());
    }

    private static UUID contributionKey(UUID needId, UUID donationId) {
        return UUID.nameUUIDFromBytes(("need-contrib:" + needId + ":" + donationId).getBytes(StandardCharsets.UTF_8));
    }

    private Optional<Need> lockNeed(UUID needId, UUID eventId) {
        Optional<Need> need = needRepository.findByIdForUpdate(needId);
        if (need.isEmpty()) {
            log.warn("Evenement {} ignore : besoin {} introuvable", eventId, needId);
        }
        return need;
    }

    private boolean alreadyProcessed(UUID eventId) {
        if (eventId != null && processedEventRepository.existsById(eventId)) {
            log.info("Evenement {} deja traite, ignore", eventId);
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
