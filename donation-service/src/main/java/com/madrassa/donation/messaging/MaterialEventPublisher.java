package com.madrassa.donation.messaging;

import com.madrassa.common.event.KafkaTopics;
import com.madrassa.common.event.MaterialDonationUpdatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Publie {@code donation.material.updated} apres commit SQL. */
@Component
public class MaterialEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(MaterialEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public MaterialEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishAfterCommit(MaterialDonationUpdatedEvent event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(event);
                }
            });
        } else {
            send(event);
        }
    }

    private void send(MaterialDonationUpdatedEvent event) {
        String key = (event.needId() != null ? event.needId() : event.donationId()).toString();
        kafkaTemplate.send(KafkaTopics.DONATION_MATERIAL_UPDATED, key, event).whenComplete((r, ex) -> {
            if (ex != null) {
                log.error("Echec d'envoi de {} (don {})", KafkaTopics.DONATION_MATERIAL_UPDATED, event.donationId(), ex);
            } else {
                log.info("Evenement {} publie (don {}, statut {}, offset {})",
                        KafkaTopics.DONATION_MATERIAL_UPDATED, event.donationId(), event.newStatus(),
                        r.getRecordMetadata().offset());
            }
        });
    }
}
