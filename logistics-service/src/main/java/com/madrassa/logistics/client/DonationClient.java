package com.madrassa.logistics.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.UUID;

/**
 * Client OpenFeign vers donation-service pour valider qu'un don materiel est ACCEPTED
 * et le basculer au statut IN_COLLECTION lors de la planification d'une collecte (CU-20).
 */
@FeignClient(name = "donation-service", fallbackFactory = DonationClientFallbackFactory.class)
public interface DonationClient {

    @PostMapping("/api/donations/material/{id}/collect")
    void markInCollection(@PathVariable("id") UUID donationId);
}
