package com.madrassa.auth.dto;

import com.madrassa.common.enums.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank @Email String email,
        @NotBlank
        @Size(min = 8, max = 100)
        @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "doit contenir une minuscule, une majuscule et un chiffre")
        String password,
        String phone,
        @NotNull Role role,
        /** Obligatoire uniquement si role = BENEFICIARY. */
        @Valid StructureRequest structure) {
}