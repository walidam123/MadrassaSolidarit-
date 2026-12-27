package com.madrassa.media.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class AuthStructureClientFallbackFactory implements FallbackFactory<AuthStructureClient> {

    private static final Logger log = LoggerFactory.getLogger(AuthStructureClientFallbackFactory.class);

    @Override
    public AuthStructureClient create(Throwable cause) {
        return () -> log.warn("Impossible de notifier auth-user-service pour la revalidation : {}", cause.getMessage());
    }
}
