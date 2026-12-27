package com.madrassa.analytics.messaging;

import com.madrassa.analytics.service.AnalyticsIngestionService;
import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.common.event.KafkaTopics;
import com.madrassa.common.event.MaterialDonationUpdatedEvent;
import com.madrassa.common.event.PayPalDonationCompletedEvent;
import com.madrassa.common.event.StructureValidatedEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Consommateurs Kafka pour les 4 topics metier de MadrassaSolidarite. */
@Component
public class AnalyticsEventListener {

    private final AnalyticsIngestionService ingestionService;

    public AnalyticsEventListener(AnalyticsIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @KafkaListener(topics = KafkaTopics.STRUCTURE_VALIDATED,
            properties = "spring.json.value.default.type=com.madrassa.common.event.StructureValidatedEvent")
    public void onStructureValidated(StructureValidatedEvent event) {
        ingestionService.onStructureValidated(event);
    }

    @KafkaListener(topics = KafkaTopics.DONATION_PAYPAL_COMPLETED,
            properties = "spring.json.value.default.type=com.madrassa.common.event.PayPalDonationCompletedEvent")
    public void onPayPalCompleted(PayPalDonationCompletedEvent event) {
        ingestionService.onPayPalDonationCompleted(event);
    }

    @KafkaListener(topics = KafkaTopics.DONATION_MATERIAL_UPDATED,
            properties = "spring.json.value.default.type=com.madrassa.common.event.MaterialDonationUpdatedEvent")
    public void onMaterialUpdated(MaterialDonationUpdatedEvent event) {
        ingestionService.onMaterialDonationUpdated(event);
    }

    @KafkaListener(topics = KafkaTopics.LOGISTICS_DELIVERY_CONFIRMED,
            properties = "spring.json.value.default.type=com.madrassa.common.event.DeliveryConfirmedEvent")
    public void onDeliveryConfirmed(DeliveryConfirmedEvent event) {
        ingestionService.onDeliveryConfirmed(event);
    }
}
