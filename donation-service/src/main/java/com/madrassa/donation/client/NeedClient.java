package com.madrassa.donation.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

/**
 * Client OpenFeign vers need-service (resolu par Eureka, charge repartie).
 * Timeouts : spring.cloud.openfeign.client.config.default.* ; circuit breaker Resilience4j + fallback.
 */
@FeignClient(name = "need-service", fallbackFactory = NeedClientFallbackFactory.class)
public interface NeedClient {

    @GetMapping("/api/needs/{id}")
    NeedInfo getNeed(@PathVariable("id") UUID id);
}