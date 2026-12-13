package com.madrassa.auth.security;

import com.madrassa.auth.entity.BeneficiaryStructure;
import com.madrassa.auth.entity.User;
import com.madrassa.common.enums.Role;
import com.madrassa.common.enums.ValidationStatus;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-key-with-at-least-32-bytes-0123456789";

    private final JwtService jwtService = new JwtService(new JwtProperties(SECRET, 15, 7));

    private User user(Role role) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setRole(role);
        return u;
    }

    @Test
    void accessToken_containsSubRoleAndStructureStatus() {
        User u = user(Role.BENEFICIARY);
        BeneficiaryStructure s = new BeneficiaryStructure();
        s.setValidationStatus(ValidationStatus.PENDING);
        u.setStructure(s);

        Claims claims = jwtService.parse(jwtService.generateAccessToken(u));

        assertEquals(u.getId().toString(), claims.getSubject());
        assertEquals("BENEFICIARY", claims.get("role", String.class));
        assertEquals("PENDING", claims.get("structureStatus", String.class));
    }

    @Test
    void accessToken_withoutStructure_hasNoStructureStatusClaim() {
        Claims claims = jwtService.parse(jwtService.generateAccessToken(user(Role.DONOR)));
        assertNull(claims.get("structureStatus"));
    }

    @Test
    void accessToken_ttlIsFifteenMinutes() {
        assertEquals(15 * 60, jwtService.accessTokenTtlSeconds());
    }

    @Test
    void expiredToken_isRejected() {
        JwtService expiring = new JwtService(new JwtProperties(SECRET, -1, 7));
        String token = expiring.generateAccessToken(user(Role.DONOR));
        assertThrows(ExpiredJwtException.class, () -> jwtService.parse(token));
    }

    @Test
    void tamperedToken_isRejected() {
        String token = jwtService.generateAccessToken(user(Role.ADMIN));
        String tampered = token.substring(0, token.length() - 2) + "xx";
        assertThrows(JwtException.class, () -> jwtService.parse(tampered));
    }

    @Test
    void tokenSignedWithAnotherSecret_isRejected() {
        JwtService other = new JwtService(new JwtProperties("another-secret-key-with-at-least-32-bytes-9876543210", 15, 7));
        String token = other.generateAccessToken(user(Role.ADMIN));
        assertThrows(JwtException.class, () -> jwtService.parse(token));
    }
}
