package com.madrassa.auth.service;

import com.madrassa.auth.dto.AuthResponse;
import com.madrassa.auth.dto.ChangeEmailRequest;
import com.madrassa.auth.dto.ChangePasswordRequest;
import com.madrassa.auth.entity.User;
import com.madrassa.auth.exception.BadRequestException;
import com.madrassa.auth.exception.ConflictException;
import com.madrassa.auth.exception.ForbiddenException;
import com.madrassa.auth.repository.RefreshTokenRepository;
import com.madrassa.auth.repository.UserRepository;
import com.madrassa.common.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private AuthService authService;
    @Mock
    private StructureService structureService;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UserService userService;
    private User user;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, refreshTokenRepository, encoder, authService, structureService);
        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("sara@mail.com");
        user.setRole(Role.DONOR);
        user.setPasswordHash(encoder.encode("OldPassw0rd"));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    @Test
    void changePassword_withCorrectCurrentPassword_rehashesRevokesAndIssuesNewTokens() {
        AuthResponse tokens = mock(AuthResponse.class);
        when(authService.issueTokens(user)).thenReturn(tokens);

        AuthResponse res = userService.changePassword(user.getId(),
                new ChangePasswordRequest("OldPassw0rd", "NewPassw0rd"));

        assertSame(tokens, res);
        assertTrue(encoder.matches("NewPassw0rd", user.getPasswordHash()));
        verify(refreshTokenRepository).revokeAllByUserId(user.getId());
        verify(userRepository).save(user);
    }

    @Test
    void changePassword_withWrongCurrentPassword_isBadRequest() {
        assertThrows(BadRequestException.class, () -> userService.changePassword(user.getId(),
                new ChangePasswordRequest("WrongPass1", "NewPassw0rd")));
        verify(refreshTokenRepository, never()).revokeAllByUserId(any());
        assertTrue(encoder.matches("OldPassw0rd", user.getPasswordHash()));
    }

    @Test
    void changePassword_sameAsCurrent_isBadRequest() {
        assertThrows(BadRequestException.class, () -> userService.changePassword(user.getId(),
                new ChangePasswordRequest("OldPassw0rd", "OldPassw0rd")));
    }

    @Test
    void changeEmail_toEmailAlreadyUsed_isConflict() {
        when(userRepository.existsByEmailIgnoreCase("taken@mail.com")).thenReturn(true);
        assertThrows(ConflictException.class, () -> userService.changeEmail(user.getId(),
                new ChangeEmailRequest("taken@mail.com", "OldPassw0rd")));
        assertEquals("sara@mail.com", user.getEmail());
    }

    @Test
    void changeEmail_valid_updatesLowercaseEmailAndRevokesTokens() {
        when(userRepository.existsByEmailIgnoreCase("new@mail.com")).thenReturn(false);
        userService.changeEmail(user.getId(), new ChangeEmailRequest("New@Mail.com", "OldPassw0rd"));
        assertEquals("new@mail.com", user.getEmail());
        verify(refreshTokenRepository).revokeAllByUserId(user.getId());
    }

    @Test
    void updateMyStructure_withoutStructure_isForbidden() {
        assertThrows(ForbiddenException.class, () -> userService.updateMyStructure(user.getId(), null));
    }
}
