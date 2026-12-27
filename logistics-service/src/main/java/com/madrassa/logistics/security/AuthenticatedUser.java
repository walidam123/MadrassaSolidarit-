package com.madrassa.logistics.security;

import java.util.UUID;

/** Identite extraite du JWT (claims sub, role, structureId, structureStatus). */
public record AuthenticatedUser(UUID userId, String role, UUID structureId, String structureStatus) {

    /** RG-01 : seule une structure beneficiaire validee (APPROVED) peut publier. */
    public boolean isApprovedBeneficiary() {
        return "BENEFICIARY".equals(role) && "APPROVED".equals(structureStatus) && structureId != null;
    }
}
