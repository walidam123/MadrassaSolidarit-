package com.madrassa.logistics.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ConfirmReceptionRequest(
        @NotNull @Min(1) Integer receivedQuantity,
        @Size(max = 1000) String comment) {
}
