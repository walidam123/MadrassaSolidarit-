package com.madrassa.auth.service;

import com.madrassa.auth.dto.AuthResponse;
import com.madrassa.auth.dto.LoginRequest;
import com.madrassa.auth.dto.RefreshRequest;
import com.madrassa.auth.dto.RegisterRequest;
import com.madrassa.auth.dto.StructureRequest;
import com.madrassa.auth.dto.UserMapper;
import com.madrassa.auth.entity.BeneficiaryStructure;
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
import com.madrassa.common.enums.ValidationStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    public AuthService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService, JwtProperties jwtProperties) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
    }

    /** RF-01 : inscription Donateur ou Structure beneficiaire (statut initial PENDING). */
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (req.role() != Role.DONOR && req.role() != Role.BENEFICIARY) {
            throw new BadRequestException("Seuls les roles DONOR et BENEFICIARY peuvent s'inscrire");
        }
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Un compte existe deja avec cet email");
        }

        User user = new User();
        user.setFirstName(req.firstName().trim());
        user.setLastName(req.lastName().trim());
        user.setEmail(email);
        user.setPhone(req.phone());
        user.setRole(req.role());
        user.setPasswordHash(passwordEncoder.encode(req.password()));

        if (req.role() == Role.BENEFICIARY) {
            if (req.structure() == null) {
                throw new BadRequestException("Les informations de la structure sont obligatoires pour un beneficiaire");
            }
            user.setStructure(toStructure(req.structure()));
        }

        User saved = userRepository.save(user);
        return issueTokens(saved);
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        User user = userRepository.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(() -> new UnauthorizedException("Identifiants invalides"));
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Identifiants invalides");
        }
        if (!user.isEnabled()) {
            throw new UnauthorizedException("Compte desactive");
        }
        return issueTokens(user);
    }

    /**
     * Renouvellement avec rotation : l'ancien refresh token est revoque et un nouveau est emis.
     * Si un token deja revoque est rejoue (vol probable), tous les tokens de l'utilisateur sont revoques ;
     * {@code noRollbackFor} garantit que cette revocation est bien commitee malgre l'exception.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResponse refresh(RefreshRequest req) {
        RefreshToken token = refreshTokenRepository.findByToken(req.refreshToken())
                .orElseThrow(() -> new UnauthorizedException("Refresh token invalide"));
        User user = token.getUser();

        if (token.isRevoked()) {
            refreshTokenRepository.revokeAllByUserId(user.getId());
            throw new UnauthorizedException("Refresh token revoque");
        }
        if (token.isExpired()) {
            throw new UnauthorizedException("Refresh token expire");
        }
        if (!user.isEnabled()) {
            throw new UnauthorizedException("Compte desactive");
        }

        token.setRevoked(true);
        refreshTokenRepository.save(token);
        return issueTokens(user);
    }

    /** Deconnexion : revoque le refresh token (idempotent). */
    @Transactional
    public void logout(RefreshRequest req) {
        refreshTokenRepository.findByToken(req.refreshToken()).ifPresent(t -> {
            t.setRevoked(true);
            refreshTokenRepository.save(t);
        });
    }

    /** Emet un nouveau couple de jetons (apres connexion, changement de mot de passe ou d'email). */
    public AuthResponse issueTokens(User user) {
        String access = jwtService.generateAccessToken(user);

        RefreshToken refresh = new RefreshToken();
        refresh.setToken(generateOpaqueToken());
        refresh.setUser(user);
        refresh.setExpiresAt(LocalDateTime.now().plusDays(jwtProperties.refreshTokenDays()));
        refreshTokenRepository.save(refresh);

        return new AuthResponse(access, refresh.getToken(), "Bearer", jwtService.accessTokenTtlSeconds(),
                UserMapper.toResponse(user));
    }

    private static String generateOpaqueToken() {
        byte[] bytes = new byte[48];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Conversion partagee avec l'administration des comptes. */
    public static BeneficiaryStructure toStructure(StructureRequest r) {
        BeneficiaryStructure s = new BeneficiaryStructure();
        s.setName(r.name().trim());
        s.setType(r.type());
        s.setRegion(r.region() != null ? r.region().trim() : null);
        s.setProvince(r.province() != null && !r.province().isBlank() ? r.province().trim() : null);
        s.setCity(r.city() != null ? r.city().trim() : null);
        s.setAddress(r.address() != null && !r.address().isBlank() ? r.address().trim() : null);
        s.setLatitude(r.latitude());
        s.setLongitude(r.longitude());
        s.setDocumentUrl(r.documentUrl());
        s.setDescription(r.description() != null && !r.description().isBlank() ? r.description().trim() : null);
        s.setValidationStatus(ValidationStatus.PENDING);
        return s;
    }
}
