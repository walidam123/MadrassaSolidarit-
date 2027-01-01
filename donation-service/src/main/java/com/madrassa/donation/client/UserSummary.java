package com.madrassa.donation.client;

import java.util.UUID;

public record UserSummary(UUID id, String fullName, String email) {
}
