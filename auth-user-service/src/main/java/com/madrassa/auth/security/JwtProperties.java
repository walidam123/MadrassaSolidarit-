package com.madrassa.auth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Proprietes "jwt.*". Le secret doit faire au moins 32 octets (HS256) et etre injecte par
 * variable d'environnement en production.
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("15") long accessTokenMinutes,
        @DefaultValue("7") long refreshTokenDays) {
}
