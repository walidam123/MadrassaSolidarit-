package com.madrassa.auth.messaging;

import com.madrassa.common.event.KafkaTopics;
import com.madrassa.common.event.StructureValidatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/** Producteur Kafka du topic {@code structure.validated} (cle de partition = id de la structure). */
@Component
public class StructureEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(StructureEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public StructureEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(StructureValidatedEvent event) {
        kafkaTemplate.send(KafkaTopics.STRUCTURE_VALIDATED, event.structureId().toString(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Echec d'envoi de l'evenement {} (structure {})",
                                KafkaTopics.STRUCTURE_VALIDATED, event.structureId(), ex);
                    } else {
                        log.info("Evenement {} publie (structure {}, offset {})", KafkaTopics.STRUCTURE_VALIDATED,
                                event.structureId(), result.getRecordMetadata().offset());
                    }
                });
    }
}
