package com.madrassa.logistics.client;

import com.madrassa.logistics.exception.ApiException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class DonationClientFallbackFactory implements FallbackFactory<DonationClient> {

    private static final Logger log = LoggerFactory.getLogger(DonationClientFallbackFactory.class);

    @Override
    public DonationClient create(Throwable cause) {
        return donationId -> {
            if (cause instanceof FeignException.NotFound) {
                throw ApiException.notFound("Don materiel introuvable : " + donationId);
            }
            if (cause instanceof FeignException.Conflict) {
                throw ApiException.conflict("Le don " + donationId + " doit etre au statut ACCEPTED pour etre collecte");
            }
            if (cause instanceof FeignException.BadRequest) {
                throw ApiException.badRequest("Don materiel invalide pour la collecte : " + donationId);
            }
            log.warn("donation-service indisponible pour le don {} : {}", donationId, cause.toString());
            throw ApiException.unavailable("donation-service indisponible, veuillez reessayer plus tard");
        };
    }
}
