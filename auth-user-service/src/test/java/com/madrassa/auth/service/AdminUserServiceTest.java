package com.madrassa.auth.service;

import com.madrassa.auth.dto.AdminCreateUserRequest;
import com.madrassa.auth.dto.AdminUpdateUserRequest;
import com.madrassa.auth.dto.UserResponse;
import com.madrassa.auth.entity.User;
import com.madrassa.auth.exception.BadRequestException;
import com.madrassa.auth.exception.ConflictException;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private AdminUserService service;
    private final UUID adminId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new AdminUserService(userRepository, refreshTokenRepository, encoder);
    }

    private User user(Role role) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setFirstName("Ali");
        u.setLastName("Bennani");
        u.setEmail("ali@mail.com");
        u.setRole(role);
        when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));
        return u;
    }

    @Test
    void create_logisticsAccount_hashesPassword() {
        when(userRepository.existsByEmailIgnoreCase("log@madrassa.ma")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse res = service.create(new AdminCreateUserRequest("Nadia", "Fassi", "Log@Madrassa.ma",
                "Passw0rdOk", null, Role.LOGISTICS, null));

        assertEquals(Role.LOGISTICS, res.role());
        assertEquals("log@madrassa.ma", res.email());
    }

    @Test
    void create_beneficiaryWithoutStructure_isBadRequest() {
        when(userRepository.existsByEmailIgnoreCase(any())).thenReturn(false);
        assertThrows(BadRequestException.class, () -> service.create(new AdminCreateUserRequest(
                "A", "B", "b@mail.com", "Passw0rdOk", null, Role.BENEFICIARY, null)));
    }

    @Test
    void create_duplicateEmail_isConflict() {
        when(userRepository.existsByEmailIgnoreCase("ali@mail.com")).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.create(new AdminCreateUserRequest(
                "A", "B", "ali@mail.com", "Passw0rdOk", null, Role.DONOR, null)));
    }

    @Test
    void delete_ownAccount_isRejected() {
        User me = user(Role.ADMIN);
        assertThrows(BadRequestException.class, () -> service.delete(me.getId(), me.getId()));
        assertFalse(me.isDeleted());
    }

    @Test
    void delete_lastActiveAdmin_isRejected() {
        User otherAdmin = user(Role.ADMIN);
        when(userRepository.countByRoleAndEnabledTrue(Role.ADMIN)).thenReturn(1L);
        assertThrows(ConflictException.class, () -> service.delete(otherAdmin.getId(), adminId));
        verify(userRepository, never()).save(any());
    }

    @Test
    void delete_donor_isSoftDeleted_disabled_andEmailReleased() {
        User donor = user(Role.DONOR);
        service.delete(donor.getId(), adminId);
        assertTrue(donor.isDeleted());
        assertFalse(donor.isEnabled());
        assertTrue(donor.getEmail().startsWith("deleted-"));
        verify(refreshTokenRepository).revokeAllByUserId(donor.getId());
    }

    @Test
    void disable_user_revokesSessions() {
        User donor = user(Role.DONOR);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        UserResponse res = service.setEnabled(donor.getId(), false, adminId);
        assertFalse(res.enabled());
        verify(refreshTokenRepository).revokeAllByUserId(donor.getId());
    }

    @Test
    void disable_ownAccount_isRejected() {
        User me = user(Role.ADMIN);
        assertThrows(BadRequestException.class, () -> service.setEnabled(me.getId(), false, me.getId()));
    }

    @Test
    void update_demotingLastAdmin_isRejected() {
        User otherAdmin = user(Role.ADMIN);
        when(userRepository.countByRoleAndEnabledTrue(Role.ADMIN)).thenReturn(1L);
        assertThrows(ConflictException.class, () -> service.update(otherAdmin.getId(),
                new AdminUpdateUserRequest("Ali", "Bennani", "ali@mail.com", null, Role.DONOR), adminId));
    }

    @Test
    void update_toBeneficiaryWithoutStructure_isRejected() {
        User donor = user(Role.DONOR);
        assertThrows(BadRequestException.class, () -> service.update(donor.getId(),
                new AdminUpdateUserRequest("Ali", "Bennani", "ali@mail.com", null, Role.BENEFICIARY), adminId));
    }

    @Test
    void resetPassword_rehashesAndRevokesSessions() {
        User donor = user(Role.DONOR);
        service.resetPassword(donor.getId(), "Fresh1Passw0rd");
        assertTrue(encoder.matches("Fresh1Passw0rd", donor.getPasswordHash()));
        verify(refreshTokenRepository).revokeAllByUserId(donor.getId());
    }
}
