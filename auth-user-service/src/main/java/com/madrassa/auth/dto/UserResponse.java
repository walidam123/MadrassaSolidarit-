package com.madrassa.auth.dto;

import com.madrassa.common.enums.Role;

import java.util.UUID;

public record UserResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        String phone,
        Role role,
        boolean enabled,
        StructureResponse structure) {
}