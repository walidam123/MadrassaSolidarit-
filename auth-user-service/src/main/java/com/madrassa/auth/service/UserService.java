package com.madrassa.auth.service;

import com.madrassa.auth.dto.UpdateProfileRequest;
import com.madrassa.auth.dto.UserMapper;
import com.madrassa.auth.dto.UserResponse;
import com.madrassa.auth.entity.User;
import com.madrassa.auth.exception.NotFoundException;
import com.madrassa.auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(UUID userId) {
        return UserMapper.toResponse(find(userId));
    }

    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest req) {
        User user = find(userId);
        user.updateProfile(req.firstName().trim(), req.lastName().trim(), req.phone());
        return UserMapper.toResponse(userRepository.save(user));
    }

    private User find(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
    }
}
