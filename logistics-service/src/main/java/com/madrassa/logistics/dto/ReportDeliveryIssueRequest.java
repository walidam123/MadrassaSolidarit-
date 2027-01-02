package com.madrassa.logistics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Signalement d'une anomalie ou non-reception par la structure beneficiaire destinataire. */
public record ReportDeliveryIssueRequest(
        @NotBlank(message = "Le type de problème est obligatoire.")
        String issueType,
        @NotBlank(message = "Veuillez décrire le problème constaté.")
        @Size(max = 1000, message = "La description ne doit pas dépasser 1000 caractères.")
        String comment) {
}
