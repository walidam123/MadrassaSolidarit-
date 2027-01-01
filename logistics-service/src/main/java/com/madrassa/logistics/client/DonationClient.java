package com.madrassa.logistics.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.UUID;

/**
 * Client OpenFeign vers donation-service pour synchroniser le cycle de vie des dons materiels :
 * ACCEPTED -> IN_COLLECTION -> COLLECTED -> allocation stock restant -> DISTRIBUTED.
 */
@FeignClient(name = "donation-service", fallbackFactory = DonationClientFallbackFactory.class)
public interface DonationClient {

    @GetMapping("/api/donations/material/{id}")
    DonationInfo getById(@PathVariable("id") UUID donationId);

    @PostMapping("/api/donations/material/{id}/collect")
    void markInCollection(@PathVariable("id") UUID donationId);

    @PostMapping("/api/donations/material/{id}/collected")
    void markCollected(@PathVariable("id") UUID donationId);

    @PostMapping("/api/donations/material/{id}/release-collection")
    void releaseFromCollection(@PathVariable("id") UUID donationId);

    @PostMapping("/api/donations/material/{id}/allocate")
    DonationInfo allocate(@PathVariable("id") UUID donationId, @RequestBody AllocateQuantityRequest request);

    @PostMapping("/api/donations/material/{id}/deallocate")
    void deallocate(@PathVariable("id") UUID donationId, @RequestBody AllocateQuantityRequest request);

    @PostMapping("/api/donations/material/{id}/distributed")
    void markDistributed(@PathVariable("id") UUID donationId);
}
