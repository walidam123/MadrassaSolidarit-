package com.madrassa.auth.dto;

import java.util.UUID;

/** Resume minimal d'un utilisateur pour l'affichage du donateur (recus et supervision). */
public record UserSummaryResponse(UUID id, String fullName, String email) {
}
