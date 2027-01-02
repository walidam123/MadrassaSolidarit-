package com.madrassa.logistics.dto;

import jakarta.validation.constraints.Size;

/** Reponse de l'agent logistique pour clore un signalement d'anomalie de livraison. */
public record ResolveDeliveryIssueRequest(
        @Size(max = 1000, message = "La note de résolution ne doit pas dépasser 1000 caractères.")
        String resolutionNote) {
}
