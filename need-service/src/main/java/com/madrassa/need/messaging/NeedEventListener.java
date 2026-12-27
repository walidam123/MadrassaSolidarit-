package com.madrassa.need.messaging;

import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.common.event.KafkaTopics;
import com.madrassa.common.event.MaterialDonationUpdatedEvent;
import com.madrassa.common.event.PayPalDonationCompletedEvent;
import com.madrassa.need.service.NeedCoverageService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Consommateurs Kafka de need-service (groupe need-service-group). */
@Component
public class NeedEventListener {

    private final NeedCoverageService coverageService;

    public NeedEventListener(NeedCoverageService coverageService) {
        this.coverageService = coverageService;
    }

    @KafkaListener(topics = KafkaTopics.DONATION_PAYPAL_COMPLETED,
            properties = "spring.json.value.default.type=com.madrassa.common.event.PayPalDonationCompletedEvent")
    public void onPayPalCompleted(PayPalDonationCompletedEvent event) {
        coverageService.onPayPalDonationCompleted(event);
    }

    @KafkaListener(topics = KafkaTopics.DONATION_MATERIAL_UPDATED,
            properties = "spring.json.value.default.type=com.madrassa.common.event.MaterialDonationUpdatedEvent")
    public void onMaterialUpdated(MaterialDonationUpdatedEvent event) {
        coverageService.onMaterialDonationUpdated(event);
    }

    @KafkaListener(topics = KafkaTopics.LOGISTICS_DELIVERY_CONFIRMED,
            properties = "spring.json.value.default.type=com.madrassa.common.event.DeliveryConfirmedEvent")
    public void onDeliveryConfirmed(DeliveryConfirmedEvent event) {
        coverageService.onDeliveryConfirmed(event);
    }
}
