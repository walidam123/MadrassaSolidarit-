package com.madrassa.auth.controller;

import com.madrassa.auth.dto.AdminCreateUserRequest;
import com.madrassa.auth.dto.AdminResetPasswordRequest;
import com.madrassa.auth.dto.AdminUpdateUserRequest;
import com.madrassa.auth.dto.UpdateEnabledRequest;
import com.madrassa.auth.dto.UserResponse;
import com.madrassa.auth.service.AdminUserService;
import com.madrassa.common.enums.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** CU-26 : gestion des utilisateurs et roles RBAC par l'administrateur. */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Administration des utilisateurs")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    @Operation(summary = "Liste paginee des utilisateurs (recherche nom/email, filtre par role)")
    public Page<UserResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Role role,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return adminUserService.list(q, role, pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cree un compte (tous roles ; structure obligatoire pour BENEFICIARY)")
    public UserResponse create(@Valid @RequestBody AdminCreateUserRequest request) {
        return adminUserService.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifie un compte (nom, email, telephone, role)")
    public UserResponse update(@PathVariable UUID id, @Valid @RequestBody AdminUpdateUserRequest request,
                               Authentication authentication) {
        return adminUserService.update(id, request, adminId(authentication));
    }

    @PatchMapping("/{id}/enabled")
    @Operation(summary = "Active ou desactive un compte (desactivation = revocation des sessions)")
    public UserResponse updateEnabled(@PathVariable UUID id, @RequestBody UpdateEnabledRequest request,
                                      Authentication authentication) {
        return adminUserService.setEnabled(id, request.enabled(), adminId(authentication));
    }

    @PostMapping("/{id}/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Definit un nouveau mot de passe pour l'utilisateur")
    public void resetPassword(@PathVariable UUID id, @Valid @RequestBody AdminResetPasswordRequest request) {
        adminUserService.resetPassword(id, request.newPassword());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprime (logiquement) un compte utilisateur")
    public void delete(@PathVariable UUID id, Authentication authentication) {
        adminUserService.delete(id, adminId(authentication));
    }

    private static UUID adminId(Authentication authentication) {
        return UUID.fromString(authentication.getName());
    }
}
