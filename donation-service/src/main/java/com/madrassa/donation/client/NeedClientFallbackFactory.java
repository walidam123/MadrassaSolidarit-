package com.madrassa.donation.client;

import com.madrassa.donation.exception.ApiException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * Appelee quand l'appel echoue (404, timeout, circuit ouvert...). 404 -> "besoin introuvable" ;
 * toute autre cause -> 503 (degradation controlee, pas de panne en cascade).
 */
@Component
public class NeedClientFallbackFactory implements FallbackFactory<NeedClient> {

    private static final Logger log = LoggerFactory.getLogger(NeedClientFallbackFactory.class);

    @Override
    public NeedClient create(Throwable cause) {
        return id -> {
            if (cause instanceof FeignException.NotFound) {
                throw ApiException.notFound("Ce besoin scolaire est introuvable.");
            }
            log.warn("need-service indisponible pour le besoin {} : {}", id, cause.toString());
            throw ApiException.unavailable(
                    "Vérification momentanément indisponible. Veuillez réessayer dans quelques instants.");
        };
    }
}