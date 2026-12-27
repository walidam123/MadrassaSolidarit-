package com.madrassa.logistics.messaging;

import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.common.event.KafkaTopics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Publie {@code logistics.delivery.confirmed} apres validation de la transaction SQL.
 */
@Component
public class DeliveryEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(DeliveryEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public DeliveryEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishAfterCommit(DeliveryConfirmedEvent event) {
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

    private void send(DeliveryConfirmedEvent event) {
        String key = (event.needId() != null ? event.needId() : event.donationId()).toString();
        kafkaTemplate.send(KafkaTopics.LOGISTICS_DELIVERY_CONFIRMED, key, event).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Echec d'envoi de {} (distribution {})",
                        KafkaTopics.LOGISTICS_DELIVERY_CONFIRMED, event.distributionId(), ex);
            } else {
                log.info("Evenement {} publie (distribution {}, offset {})",
                        KafkaTopics.LOGISTICS_DELIVERY_CONFIRMED, event.distributionId(),
                        result.getRecordMetadata().offset());
            }
        });
    }
}
