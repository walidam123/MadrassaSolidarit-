package com.madrassa.auth.controller;

import com.madrassa.auth.dto.AuthResponse;
import com.madrassa.auth.dto.ChangeEmailRequest;
import com.madrassa.auth.dto.ChangePasswordRequest;
import com.madrassa.auth.dto.StructureResponse;
import com.madrassa.auth.dto.UpdateProfileRequest;
import com.madrassa.auth.dto.UpdateStructureRequest;
import com.madrassa.auth.dto.UserResponse;
import com.madrassa.auth.dto.UserSummaryResponse;
import com.madrassa.auth.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Mon compte")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    @Operation(summary = "Profil de l'utilisateur connecte")
    public UserResponse me(Authentication authentication) {
        return userService.getProfile(userId(authentication));
    }

    @GetMapping("/{id}/summary")
    @Operation(summary = "Resume identite (proprietaire, LOGISTICS ou ADMIN)")
    public UserSummaryResponse summary(@PathVariable UUID id, Authentication authentication) {
        boolean privileged = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_LOGISTICS".equals(a.getAuthority()));
        return userService.getSummary(id, userId(authentication), privileged);
    }

    @PutMapping("/me")
    @Operation(summary = "Modifie nom, prenom et telephone")
    public UserResponse updateMe(Authentication authentication, @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(userId(authentication), request);
    }

    @PutMapping("/me/password")
    @Operation(summary = "Change le mot de passe (ancien mot de passe requis) ; renvoie de nouveaux jetons")
    public AuthResponse changePassword(Authentication authentication,
                                       @Valid @RequestBody ChangePasswordRequest request) {
        return userService.changePassword(userId(authentication), request);
    }

    @PutMapping("/me/email")
    @Operation(summary = "Change l'adresse email (mot de passe requis) ; renvoie de nouveaux jetons")
    public AuthResponse changeEmail(Authentication authentication, @Valid @RequestBody ChangeEmailRequest request) {
        return userService.changeEmail(userId(authentication), request);
    }

    @PutMapping("/me/structure")
    @PreAuthorize("hasRole('BENEFICIARY')")
    @Operation(summary = "Modifie les informations de ma structure (nom/type => revalidation si deja validee)")
    public StructureResponse updateMyStructure(Authentication authentication,
                                               @Valid @RequestBody UpdateStructureRequest request) {
        return userService.updateMyStructure(userId(authentication), request);
    }

    @PostMapping("/me/structure/revalidate")
    @PreAuthorize("hasRole('BENEFICIARY')")
    @Operation(summary = "Soumet de nouveau la structure a validation (apres changement de justificatifs)")
    public StructureResponse requestRevalidation(Authentication authentication) {
        return userService.requestRevalidation(userId(authentication));
    }

    private static UUID userId(Authentication authentication) {
        return UUID.fromString(authentication.getName());
    }
}
