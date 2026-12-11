package com.easyessay.domain.user.service;

import com.easyessay.domain.user.entity.UserEntity;
import com.easyessay.domain.user.entity.UserProfileEntity;
import com.easyessay.domain.user.repository.UserProfileRepository;
import com.easyessay.domain.user.repository.UserRepository;
import com.easyessay.exception.AppException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public AuthService(UserRepository userRepository, UserProfileRepository profileRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode("dummy_password");
    }

    @Transactional
    public UserEntity register(String username, String password, String displayName, String bio) {
        if (userRepository.existsByUsername(username)) {
            throw AppException.conflict("Nome de usuário já está em uso.");
        }

        UserEntity user = UserEntity.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode(password))
                .build();
        user = userRepository.save(user);

        UserProfileEntity profile = UserProfileEntity.builder()
                .userId(user.getId())
                .displayName(displayName)
                .bio(bio != null && !bio.isEmpty() ? bio : null)
                .build();
        profileRepository.save(profile);

        return user;
    }

    public UserEntity login(String username, String password) {
        UserEntity user = userRepository.findByUsername(username).orElse(null);

        String hashToVerify = user != null ? user.getPasswordHash() : dummyHash;
        boolean valid = passwordEncoder.matches(password, hashToVerify);

        if (user == null || !valid) {
            throw AppException.unauthorized("Credenciais inválidas.");
        }

        return user;
    }

    public Map<String, String> getCurrentUser(String userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.notFound("User not found"));
        return Map.of("id", user.getId(), "username", user.getUsername());
    }
}
