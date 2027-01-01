package com.madrassa.auth.service;

import com.madrassa.auth.dto.AuthResponse;
import com.madrassa.auth.dto.ChangeEmailRequest;
import com.madrassa.auth.dto.ChangePasswordRequest;
import com.madrassa.auth.dto.StructureResponse;
import com.madrassa.auth.dto.UpdateProfileRequest;
import com.madrassa.auth.dto.UpdateStructureRequest;
import com.madrassa.auth.dto.UserMapper;
import com.madrassa.auth.dto.UserResponse;
import com.madrassa.auth.dto.UserSummaryResponse;
import com.madrassa.auth.entity.User;
import com.madrassa.auth.exception.BadRequestException;
import com.madrassa.auth.exception.ConflictException;
import com.madrassa.auth.exception.ForbiddenException;
import com.madrassa.auth.exception.NotFoundException;
import com.madrassa.auth.repository.RefreshTokenRepository;
import com.madrassa.auth.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Gestion du compte par l'utilisateur lui-meme (RF-03, CU-05, CU-13). */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final StructureService structureService;

    public UserService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder, AuthService authService,
                       StructureService structureService) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authService = authService;
        this.structureService = structureService;
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(UUID userId) {
        return UserMapper.toResponse(find(userId));
    }

    /** Resume (nom complet + email) accessible a l'utilisateur lui-meme, LOGISTICS ou ADMIN. */
    @Transactional(readOnly = true)
    public UserSummaryResponse getSummary(UUID targetUserId, UUID callerId, boolean isPrivileged) {
        if (!isPrivileged && !targetUserId.equals(callerId)) {
            throw new ForbiddenException("Vous n'avez pas accès aux informations de cet utilisateur.");
        }
        User user = find(targetUserId);
        String fullName = (user.getFirstName() + " " + user.getLastName()).trim();
        return new UserSummaryResponse(user.getId(), fullName, user.getEmail());
    }

    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest req) {
        User user = find(userId);
        user.updateProfile(req.firstName().trim(), req.lastName().trim(), req.phone());
        return UserMapper.toResponse(userRepository.save(user));
    }

    /**
     * Changement de mot de passe : l'ancien mot de passe est exige, tous les refresh tokens existants
     * sont revoques (deconnexion des autres appareils) puis un nouveau couple de jetons est emis.
     * Erreur 400 (et non 401) pour ne pas declencher le renouvellement automatique cote front.
     */
    @Transactional
    public AuthResponse changePassword(UUID userId, ChangePasswordRequest req) {
        User user = find(userId);
        requireCurrentPassword(user, req.currentPassword());
        if (passwordEncoder.matches(req.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Le nouveau mot de passe doit etre different de l'actuel");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userRepository.save(user);
        refreshTokenRepository.revokeAllByUserId(user.getId());
        return authService.issueTokens(user);
    }

    /** Changement d'email : mot de passe actuel exige, unicite verifiee, nouveaux jetons (claim email). */
    @Transactional
    public AuthResponse changeEmail(UUID userId, ChangeEmailRequest req) {
        User user = find(userId);
        requireCurrentPassword(user, req.currentPassword());
        String email = req.newEmail().trim().toLowerCase();
        if (!email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Un compte existe deja avec cet email");
        }
        user.setEmail(email);
        userRepository.save(user);
        refreshTokenRepository.revokeAllByUserId(user.getId());
        return authService.issueTokens(user);
    }

    /** CU-13 : la structure beneficiaire modifie ses informations. */
    @Transactional
    public StructureResponse updateMyStructure(UUID userId, UpdateStructureRequest req) {
        return structureService.updateByOwner(requireStructureOwner(userId), req);
    }

    /** Appele (via media-service) apres depot ou suppression d'un justificatif PDF. */
    @Transactional
    public StructureResponse requestRevalidation(UUID userId) {
        return structureService.requestRevalidation(requireStructureOwner(userId));
    }

    private User requireStructureOwner(UUID userId) {
        User user = find(userId);
        if (user.getStructure() == null) {
            throw new ForbiddenException("Ce compte n'est rattache a aucune structure beneficiaire");
        }
        return user;
    }

    private void requireCurrentPassword(User user, String currentPassword) {
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BadRequestException("Mot de passe actuel incorrect");
        }
    }

    private User find(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
    }
}
