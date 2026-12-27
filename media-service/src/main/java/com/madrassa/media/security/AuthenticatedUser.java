package com.madrassa.media.security;

import java.util.UUID;

/** Identite extraite du JWT (claims sub, role, structureId, structureStatus). */
public record AuthenticatedUser(UUID userId, String role, UUID structureId, String structureStatus) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isBeneficiaryOwner(UUID targetStructureId) {
        return "BENEFICIARY".equals(role) && targetStructureId != null && targetStructureId.equals(structureId);
    }

    public boolean canAccessStructurePrivateMedia(UUID targetStructureId) {
        return isAdmin() || isBeneficiaryOwner(targetStructureId);
    }
}
