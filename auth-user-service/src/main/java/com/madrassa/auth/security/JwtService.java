package com.madrassa.auth.security;

import com.madrassa.auth.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/** Emission et validation des Access Tokens JWT (HS256). */
@Service
public class JwtService {

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_STRUCTURE_STATUS = "structureStatus";
    public static final String CLAIM_STRUCTURE_ID = "structureId";
    public static final String CLAIM_STRUCTURE_NAME = "structureName";
    public static final String CLAIM_NAME = "name";
    public static final String CLAIM_EMAIL = "email";

    private final SecretKey key;
    private final JwtProperties properties;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    /** Claims : sub (UUID utilisateur), role, structureStatus (beneficiaires uniquement), exp. */
    public String generateAccessToken(User user) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(user.getId()))
                .claim(CLAIM_ROLE, user.getRole().name())
                // Nom et email : utilises par donation-service pour personnaliser les recus
                .claim(CLAIM_NAME, (nz(user.getFirstName()) + " " + nz(user.getLastName())).trim())
                .claim(CLAIM_EMAIL, nz(user.getEmail()))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofMinutes(properties.accessTokenMinutes()))));
        if (user.getStructure() != null) {
            builder.claim(CLAIM_STRUCTURE_STATUS, user.getStructure().getValidationStatus().name());
            if (user.getStructure().getId() != null) {
                // Necessaire a need-service pour rattacher un besoin a sa structure
                builder.claim(CLAIM_STRUCTURE_ID, user.getStructure().getId().toString());
            }
            if (user.getStructure().getName() != null) {
                builder.claim(CLAIM_STRUCTURE_NAME, user.getStructure().getName());
            }
        }
        return builder.signWith(key, Jwts.SIG.HS256).compact();
    }

    /**
     * Verifie signature + expiration et retourne les claims.
     *
     * @throws JwtException si le token est invalide, falsifie ou expire
     */
    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    public long accessTokenTtlSeconds() {
        return Duration.ofMinutes(properties.accessTokenMinutes()).toSeconds();
    }
}
