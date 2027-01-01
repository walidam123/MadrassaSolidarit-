package com.madrassa.auth.client;

import com.madrassa.auth.exception.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class MediaClientFallbackFactory implements FallbackFactory<MediaClient> {

    private static final Logger log = LoggerFactory.getLogger(MediaClientFallbackFactory.class);

    @Override
    public MediaClient create(Throwable cause) {
        return structureId -> {
            log.warn("media-service indisponible (structure {}) : {}", structureId, cause.toString());
            throw new ServiceUnavailableException(
                    "Impossible de vérifier les justificatifs pour le moment. Veuillez réessayer dans quelques instants.");
        };
    }
}