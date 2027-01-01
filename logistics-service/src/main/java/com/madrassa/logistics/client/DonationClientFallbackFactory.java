package com.madrassa.logistics.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.madrassa.logistics.exception.ApiException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class DonationClientFallbackFactory implements FallbackFactory<DonationClient> {

    private static final Logger log = LoggerFactory.getLogger(DonationClientFallbackFactory.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public DonationClient create(Throwable cause) {
        return new DonationClient() {
            @Override
            public DonationInfo getById(UUID donationId) {
                throw translate(cause, "Impossible de consulter ce don matériel.");
            }

            @Override
            public void markInCollection(UUID donationId) {
                throw translate(cause, "Ce don doit être accepté avant d'être inclus dans une collecte.");
            }

            @Override
            public void markCollected(UUID donationId) {
                throw translate(cause, "Impossible de confirmer la collecte de ce don.");
            }

            @Override
            public void releaseFromCollection(UUID donationId) {
                throw translate(cause, "Impossible de libérer ce don de la collecte.");
            }

            @Override
            public DonationInfo allocate(UUID donationId, AllocateQuantityRequest request) {
                throw translate(cause, "Impossible d'affecter cette quantité sur ce don.");
            }

            @Override
            public void deallocate(UUID donationId, AllocateQuantityRequest request) {
                log.warn("Compensation deallocate echouee pour le don {} : {}", donationId, cause.toString());
            }

            @Override
            public void markDistributed(UUID donationId) {
                log.warn("Impossible de marquer le don {} comme distribue : {}", donationId, cause.toString());
            }
        };
    }

    private static ApiException translate(Throwable cause, String fallback4xx) {
        if (cause instanceof FeignException fe) {
            int status = fe.status();
            String detail = extractDetail(fe.contentUTF8());
            if (status == 404) {
                return ApiException.notFound(detail != null ? detail : "Don matériel introuvable.");
            }
            if (status == 409) {
                return ApiException.conflict(detail != null ? detail : fallback4xx);
            }
            if (status == 400) {
                return ApiException.badRequest(detail != null ? detail : fallback4xx);
            }
            if (status >= 400 && status < 500) {
                HttpStatus resolved = HttpStatus.resolve(status);
                return new ApiException(resolved != null ? resolved : HttpStatus.BAD_REQUEST,
                        detail != null ? detail : fallback4xx);
            }
        }
        log.warn("Appel vers donation-service echoue : {}", cause.toString());
        return ApiException.unavailable(
                "Cette opération est momentanément indisponible. Veuillez réessayer dans quelques instants.");
    }

    private static String extractDetail(String body) {
        if (body == null || body.isBlank()) return null;
        try {
            JsonNode node = MAPPER.readTree(body);
            String detail = node.path("detail").asText(null);
            return (detail != null && !detail.isBlank()) ? detail : null;
        } catch (Exception ignored) {
            return null;
        }
    }
}
