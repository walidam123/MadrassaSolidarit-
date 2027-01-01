package com.madrassa.donation.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class AuthUserClientFallbackFactory implements FallbackFactory<AuthUserClient> {

    private static final Logger log = LoggerFactory.getLogger(AuthUserClientFallbackFactory.class);

    @Override
    public AuthUserClient create(Throwable cause) {
        return id -> {
            log.debug("Resolution identite utilisateur {} indisponible : {}", id, cause.getMessage());
            return null;
        };
    }
}
