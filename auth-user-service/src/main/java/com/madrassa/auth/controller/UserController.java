package com.madrassa.auth.controller;

import com.madrassa.auth.dto.UpdateProfileRequest;
import com.madrassa.auth.dto.UserResponse;
import com.madrassa.auth.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Utilisateurs")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    @Operation(summary = "Profil de l'utilisateur connecte")
    public UserResponse me(Authentication authentication) {
        return userService.getProfile(UUID.fromString(authentication.getName()));
    }

    @PutMapping("/me")
    @Operation(summary = "Modifie le profil de l'utilisateur connecte")
    public UserResponse updateMe(Authentication authentication, @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(UUID.fromString(authentication.getName()), request);
    }
}
