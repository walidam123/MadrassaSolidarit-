package com.madrassa.common.event;

/** Noms des topics Kafka (cf. CdCT, section 3.3). */
public final class KafkaTopics {

    public static final String STRUCTURE_VALIDATED = "structure.validated";
    public static final String DONATION_PAYPAL_COMPLETED = "donation.paypal.completed";
    public static final String DONATION_MATERIAL_UPDATED = "donation.material.updated";
    public static final String LOGISTICS_DELIVERY_CONFIRMED = "logistics.delivery.confirmed";

    /** Suffixe standard des Dead Letter Topics (apres 3 tentatives). */
    public static final String DLT_SUFFIX = ".DLT";

    private KafkaTopics() {
    }
}
