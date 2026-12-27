package com.madrassa.need.dto;

import com.madrassa.common.enums.PriorityLevel;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateNeedRequest(
        @NotBlank String title,
        String description,
        @NotNull UUID categoryId,
        @NotNull @Min(1) Integer requiredQuantity,
        boolean acceptsFinancial,
        /** Montant cible en MAD, obligatoire si acceptsFinancial. */
        @DecimalMin(value = "0.01") BigDecimal targetAmount,
        @NotBlank String region,
        String province,
        @NotBlank String city,
        PriorityLevel priority) {
}
