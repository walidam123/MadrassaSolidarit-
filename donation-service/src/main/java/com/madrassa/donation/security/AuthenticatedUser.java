package com.madrassa.donation.security;

import java.util.UUID;

/** Identite extraite du JWT (claims sub, role, structureId, structureStatus, name, email). */
public record AuthenticatedUser(
        UUID userId,
        String role,
        UUID structureId,
        String structureStatus,
        String name,
        String email) {

    public AuthenticatedUser(UUID userId, String role, UUID structureId, String structureStatus) {
        this(userId, role, structureId, structureStatus, null, null);
    }

    public boolean isApprovedBeneficiary() {
        return "BENEFICIARY".equals(role) && "APPROVED".equals(structureStatus) && structureId != null;
    }
}
