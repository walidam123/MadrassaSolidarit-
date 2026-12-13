package com.madrassa.auth.service;

import com.madrassa.auth.dto.AuthResponse;
import com.madrassa.auth.dto.LoginRequest;
import com.madrassa.auth.dto.RefreshRequest;
import com.madrassa.auth.dto.RegisterRequest;
import com.madrassa.auth.dto.StructureRequest;
import com.madrassa.auth.entity.RefreshToken;
import com.madrassa.auth.entity.User;
import com.madrassa.auth.exception.BadRequestException;
import com.madrassa.auth.exception.ConflictException;
import com.madrassa.auth.exception.UnauthorizedException;
import com.madrassa.auth.repository.RefreshTokenRepository;
import com.madrassa.auth.repository.UserRepository;
import com.madrassa.auth.security.JwtProperties;
import com.madrassa.auth.security.JwtService;
import com.madrassa.common.enums.Role;
import com.madrassa.common.enums.StructureType;
import com.madrassa.common.enums.ValidationStatus;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final JwtProperties PROPS =
            new JwtProperties("unit-test-secret-key-with-at-least-32-bytes-0123456789", 15, 7);

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4); // cout reduit : tests rapides
    private final JwtService jwtService = new JwtService(PROPS);

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, refreshTokenRepository, passwordEncoder, jwtService, PROPS);
    }

    private void stubSaves() {
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) {
                u.setId(UUID.randomUUID());
            }
            return u;
        });
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private RegisterRequest donorRequest() {
        return new RegisterRequest("Sara", "Alami", "Sara@Mail.com", "Passw0rdOk", "0600000000", Role.DONOR, null);
    }

    private User existingUser(String rawPassword, boolean enabled) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setEmail("sara@mail.com");
        u.setFirstName("Sara");
        u.setLastName("Alami");
        u.setRole(Role.DONOR);
        u.setEnabled(enabled);
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        return u;
    }

    private RefreshToken refreshToken(User user, boolean revoked, LocalDateTime expiresAt) {
        RefreshToken t = new RefreshToken();
        t.setToken("refresh-abc");
        t.setUser(user);
        t.setRevoked(revoked);
        t.setExpiresAt(expiresAt);
        return t;
    }

    // ---------- register ----------

    @Test
    void register_donor_hashesPasswordAndReturnsTokens() {
        stubSaves();
        when(userRepository.existsByEmailIgnoreCase("sara@mail.com")).thenReturn(false);

        AuthResponse res = authService.register(donorRequest());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("sara@mail.com", saved.getEmail());
        assertNotEquals("Passw0rdOk", saved.getPasswordHash());
        assertTrue(passwordEncoder.matches("Passw0rdOk", saved.getPasswordHash()));
        assertEquals("Bearer", res.tokenType());
        assertEquals(900, res.expiresIn());
        assertEquals(Role.DONOR.name(), jwtService.parse(res.accessToken()).get("role"));
        assertFalse(res.refreshToken().isBlank());
    }

    @Test
    void register_beneficiary_createsPendingStructure() {
        stubSaves();
        StructureRequest sr = new StructureRequest("Ecole Atlas", StructureType.SCHOOL, "Souss", "Taroudant", "Taroudant", null, null);
        RegisterRequest req = new RegisterRequest("Omar", "Idrissi", "omar@ecole.ma", "Passw0rdOk", null, Role.BENEFICIARY, sr);

        AuthResponse res = authService.register(req);

        assertEquals(ValidationStatus.PENDING, res.user().structure().validationStatus());
        Claims claims = jwtService.parse(res.accessToken());
        assertEquals("PENDING", claims.get("structureStatus", String.class));
    }

    @Test
    void register_beneficiaryWithoutStructure_isRejected() {
        when(userRepository.existsByEmailIgnoreCase(any())).thenReturn(false);
        RegisterRequest req = new RegisterRequest("Omar", "Idrissi", "omar@ecole.ma", "Passw0rdOk", null, Role.BENEFICIARY, null);

        assertThrows(BadRequestException.class, () -> authService.register(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_adminRole_isRejected() {
        RegisterRequest req = new RegisterRequest("Eve", "Root", "eve@mail.com", "Passw0rdOk", null, Role.ADMIN, null);
        assertThrows(BadRequestException.class, () -> authService.register(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_duplicateEmail_isRejected() {
        when(userRepository.existsByEmailIgnoreCase("sara@mail.com")).thenReturn(true);
        assertThrows(ConflictException.class, () -> authService.register(donorRequest()));
        verify(userRepository, never()).save(any());
    }

    // ---------- login ----------

    @Test
    void login_validCredentials_returnsTokensAndPersistsRefreshToken() {
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));
        User user = existingUser("Passw0rdOk", true);
        when(userRepository.findByEmailIgnoreCase("sara@mail.com")).thenReturn(Optional.of(user));

        AuthResponse res = authService.login(new LoginRequest("sara@mail.com", "Passw0rdOk"));

        assertEquals(user.getId().toString(), jwtService.parse(res.accessToken()).getSubject());
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken saved = captor.getValue();
        assertFalse(saved.isRevoked());
        assertTrue(saved.getExpiresAt().isAfter(LocalDateTime.now().plusDays(6)));
        assertEquals(saved.getToken(), res.refreshToken());
    }

    @Test
    void login_wrongPassword_isUnauthorized() {
        when(userRepository.findByEmailIgnoreCase("sara@mail.com")).thenReturn(Optional.of(existingUser("Passw0rdOk", true)));
        assertThrows(UnauthorizedException.class, () -> authService.login(new LoginRequest("sara@mail.com", "WrongPass1")));
    }

    @Test
    void login_unknownEmail_isUnauthorized() {
        when(userRepository.findByEmailIgnoreCase("x@mail.com")).thenReturn(Optional.empty());
        assertThrows(UnauthorizedException.class, () -> authService.login(new LoginRequest("x@mail.com", "Passw0rdOk")));
    }

    @Test
    void login_disabledAccount_isUnauthorized() {
        when(userRepository.findByEmailIgnoreCase("sara@mail.com")).thenReturn(Optional.of(existingUser("Passw0rdOk", false)));
        assertThrows(UnauthorizedException.class, () -> authService.login(new LoginRequest("sara@mail.com", "Passw0rdOk")));
    }

    // ---------- refresh ----------

    @Test
    void refresh_validToken_rotatesRefreshToken() {
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));
        User user = existingUser("Passw0rdOk", true);
        RefreshToken old = refreshToken(user, false, LocalDateTime.now().plusDays(1));
        when(refreshTokenRepository.findByToken("refresh-abc")).thenReturn(Optional.of(old));

        AuthResponse res = authService.refresh(new RefreshRequest("refresh-abc"));

        assertTrue(old.isRevoked());
        assertNotEquals("refresh-abc", res.refreshToken());
        assertEquals(user.getId().toString(), jwtService.parse(res.accessToken()).getSubject());
    }

    @Test
    void refresh_unknownToken_isUnauthorized() {
        when(refreshTokenRepository.findByToken("nope")).thenReturn(Optional.empty());
        assertThrows(UnauthorizedException.class, () -> authService.refresh(new RefreshRequest("nope")));
    }

    @Test
    void refresh_expiredToken_isUnauthorized() {
        User user = existingUser("Passw0rdOk", true);
        when(refreshTokenRepository.findByToken("refresh-abc"))
                .thenReturn(Optional.of(refreshToken(user, false, LocalDateTime.now().minusMinutes(1))));
        assertThrows(UnauthorizedException.class, () -> authService.refresh(new RefreshRequest("refresh-abc")));
    }

    @Test
    void refresh_revokedToken_revokesAllUserTokens() {
        User user = existingUser("Passw0rdOk", true);
        when(refreshTokenRepository.findByToken("refresh-abc"))
                .thenReturn(Optional.of(refreshToken(user, true, LocalDateTime.now().plusDays(1))));

        assertThrows(UnauthorizedException.class, () -> authService.refresh(new RefreshRequest("refresh-abc")));

        verify(refreshTokenRepository).revokeAllByUserId(user.getId());
    }

    // ---------- logout ----------

    @Test
    void logout_revokesToken() {
        User user = existingUser("Passw0rdOk", true);
        RefreshToken token = refreshToken(user, false, LocalDateTime.now().plusDays(1));
        when(refreshTokenRepository.findByToken("refresh-abc")).thenReturn(Optional.of(token));

        authService.logout(new RefreshRequest("refresh-abc"));

        assertTrue(token.isRevoked());
    }
}
