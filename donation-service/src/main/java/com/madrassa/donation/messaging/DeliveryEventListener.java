package com.madrassa.donation.messaging;

import com.madrassa.common.event.DeliveryConfirmedEvent;
import com.madrassa.common.event.KafkaTopics;
import com.madrassa.donation.service.MaterialDonationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Ecoute logistics.delivery.confirmed pour basculer le don materiel a DISTRIBUTED (CdCT). */
@Component
public class DeliveryEventListener {

    private final MaterialDonationService materialDonationService;

    public DeliveryEventListener(MaterialDonationService materialDonationService) {
        this.materialDonationService = materialDonationService;
    }

    @KafkaListener(topics = KafkaTopics.LOGISTICS_DELIVERY_CONFIRMED,
            properties = "spring.json.value.default.type=com.madrassa.common.event.DeliveryConfirmedEvent")
    public void onDeliveryConfirmed(DeliveryConfirmedEvent event) {
        materialDonationService.onDeliveryConfirmed(event);
    }
}
