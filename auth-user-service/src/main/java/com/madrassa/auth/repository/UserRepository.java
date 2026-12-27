package com.madrassa.auth.repository;

import com.madrassa.auth.entity.User;
import com.madrassa.common.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByStructureId(UUID structureId);

    /** Nombre d'administrateurs actifs (les comptes supprimes logiquement sont exclus par @SQLRestriction). */
    long countByRoleAndEnabledTrue(Role role);
}
