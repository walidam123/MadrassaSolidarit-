package com.madrassa.auth.dto;

import com.madrassa.common.enums.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Creation d'un compte par l'admin (tous roles). La structure est obligatoire pour BENEFICIARY. */
public record AdminCreateUserRequest(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank @Email String email,
        @NotBlank @Pattern(regexp = PasswordRules.REGEX, message = PasswordRules.MESSAGE) String password,
        String phone,
        @NotNull Role role,
        @Valid StructureRequest structure) {
}