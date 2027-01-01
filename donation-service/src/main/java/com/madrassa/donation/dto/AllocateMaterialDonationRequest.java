package com.madrassa.donation.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AllocateMaterialDonationRequest(@NotNull @Min(1) Integer quantity) {
}
