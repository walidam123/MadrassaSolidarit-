package com.madrassa.need.security;

import java.util.UUID;

/** Identite extraite du JWT (claims sub, role, structureId, structureStatus, structureName). */
public record AuthenticatedUser(
        UUID userId,
        String role,
        UUID structureId,
        String structureStatus,
        String structureName) {

    public AuthenticatedUser(UUID userId, String role, UUID structureId, String structureStatus) {
        this(userId, role, structureId, structureStatus, null);
    }

    /** RG-01 : seule une structure beneficiaire validee (APPROVED) peut publier. */
    public boolean isApprovedBeneficiary() {
        return "BENEFICIARY".equals(role) && "APPROVED".equals(structureStatus) && structureId != null;
    }
}
