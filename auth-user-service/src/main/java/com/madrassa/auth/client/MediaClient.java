package com.madrassa.auth.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

/** Client OpenFeign vers media-service : verifie la presence de justificatifs avant approbation. */
@FeignClient(name = "media-service", fallbackFactory = MediaClientFallbackFactory.class)
public interface MediaClient {

    @GetMapping("/api/media/structures/{structureId}/summary")
    MediaSummary summary(@PathVariable("structureId") UUID structureId);
}