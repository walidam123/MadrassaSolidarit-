package com.madrassa.donation.messaging;

import com.madrassa.common.event.KafkaTopics;
import com.madrassa.common.event.PayPalDonationCompletedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Publie donation.paypal.completed APRES le commit SQL : on n'annonce jamais un paiement
 * qui serait finalement annule par un rollback.
 */
@Component
public class PaymentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public PaymentEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishAfterCommit(PayPalDonationCompletedEvent event) {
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

    private void send(PayPalDonationCompletedEvent event) {
        // cle = besoin (ordre des evenements par besoin) ou, a defaut, le don
        String key = (event.needId() != null ? event.needId() : event.donationId()).toString();
        kafkaTemplate.send(KafkaTopics.DONATION_PAYPAL_COMPLETED, key, event).whenComplete((r, ex) -> {
            if (ex != null) {
                log.error("Echec d'envoi de {} (don {})", KafkaTopics.DONATION_PAYPAL_COMPLETED, event.donationId(), ex);
            } else {
                log.info("Evenement {} publie (don {}, offset {})", KafkaTopics.DONATION_PAYPAL_COMPLETED,
                        event.donationId(), r.getRecordMetadata().offset());
            }
        });
    }
}