package com.madrassa.auth.service;

import com.madrassa.auth.dto.AdminCreateUserRequest;
import com.madrassa.auth.dto.AdminUpdateUserRequest;
import com.madrassa.auth.dto.UserMapper;
import com.madrassa.auth.dto.UserResponse;
import com.madrassa.auth.entity.User;
import com.madrassa.auth.exception.BadRequestException;
import com.madrassa.auth.exception.ConflictException;
import com.madrassa.auth.exception.NotFoundException;
import com.madrassa.auth.repository.RefreshTokenRepository;
import com.madrassa.auth.repository.UserRepository;
import com.madrassa.common.enums.Role;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * CU-26 : gestion des comptes par l'administrateur (creation, modification, activation, suppression).
 * Garde-fous : pas d'auto-suppression / auto-desactivation / auto-retrogradation, et il reste toujours
 * au moins un administrateur actif.
 */
@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
                            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> list(String query, Role role, Pageable pageable) {
        Specification<User> spec = (root, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (query != null && !query.isBlank()) {
                String like = "%" + query.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("firstName")), like),
                        cb.like(cb.lower(root.get("lastName")), like),
                        cb.like(cb.lower(root.get("email")), like)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return userRepository.findAll(spec, pageable).map(UserMapper::toResponse);
    }

    @Transactional
    public UserResponse create(AdminCreateUserRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Un compte existe deja avec cet email");
        }
        if (req.role() == Role.BENEFICIARY && req.structure() == null) {
            throw new BadRequestException("Les informations de la structure sont obligatoires pour un beneficiaire");
        }
        User user = new User();
        user.setFirstName(req.firstName().trim());
        user.setLastName(req.lastName().trim());
        user.setEmail(email);
        user.setPhone(req.phone());
        user.setRole(req.role());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        if (req.role() == Role.BENEFICIARY) {
            user.setStructure(AuthService.toStructure(req.structure()));
        }
        return UserMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse update(UUID id, AdminUpdateUserRequest req, UUID adminId) {
        User user = find(id);
        String email = req.email().trim().toLowerCase();
        if (!email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Un compte existe deja avec cet email");
        }
        if (req.role() != user.getRole()) {
            if (id.equals(adminId)) {
                throw new BadRequestException("Vous ne pouvez pas modifier votre propre role");
            }
            if (req.role() == Role.BENEFICIARY && user.getStructure() == null) {
                throw new BadRequestException("Le role BENEFICIARY exige une structure rattachee au compte");
            }
            ensureNotLastAdmin(user, "retrograder");
            // le role figure dans le JWT : on force une reconnexion
            refreshTokenRepository.revokeAllByUserId(user.getId());
        }
        user.setFirstName(req.firstName().trim());
        user.setLastName(req.lastName().trim());
        user.setEmail(email);
        user.setPhone(req.phone());
        user.setRole(req.role());
        return UserMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse setEnabled(UUID id, boolean enabled, UUID adminId) {
        User user = find(id);
        if (!enabled) {
            if (id.equals(adminId)) {
                throw new BadRequestException("Vous ne pouvez pas desactiver votre propre compte");
            }
            ensureNotLastAdmin(user, "desactiver");
            refreshTokenRepository.revokeAllByUserId(user.getId());
        }
        user.setEnabled(enabled);
        return UserMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public void resetPassword(UUID id, String newPassword) {
        User user = find(id);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        refreshTokenRepository.revokeAllByUserId(user.getId());
    }

    /**
     * Suppression logique : le compte devient invisible (@SQLRestriction deleted = false) mais les dons,
     * besoins et journaux d'audit qui le referencent restent coherents (RF-25). L'email est libere
     * pour permettre une future reinscription.
     */
    @Transactional
    public void delete(UUID id, UUID adminId) {
        User user = find(id);
        if (id.equals(adminId)) {
            throw new BadRequestException("Vous ne pouvez pas supprimer votre propre compte");
        }
        ensureNotLastAdmin(user, "supprimer");
        refreshTokenRepository.revokeAllByUserId(user.getId());
        user.setEnabled(false);
        user.setDeleted(true);
        user.setEmail("deleted-" + Instant.now().toEpochMilli() + "-" + user.getEmail());
        if (user.getStructure() != null) {
            user.getStructure().setDeleted(true);
        }
        userRepository.save(user);
    }

    private void ensureNotLastAdmin(User target, String action) {
        if (target.getRole() == Role.ADMIN && target.isEnabled()
                && userRepository.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw new ConflictException("Impossible de " + action + " le dernier administrateur actif");
        }
    }

    private User find(UUID id) {
        return userRepository.findById(id).orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
    }
}
