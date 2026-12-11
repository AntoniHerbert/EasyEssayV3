package com.easyessay.domain.user.service;

import com.easyessay.domain.user.entity.UserEntity;
import com.easyessay.domain.user.entity.UserProfileEntity;
import com.easyessay.domain.user.repository.UserProfileRepository;
import com.easyessay.domain.user.repository.UserRepository;
import com.easyessay.exception.AppException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserProfileRepository profileRepository;
    private final UserRepository userRepository;

    public Map<String, Object> getProfileByUserId(String userId) {
        UserProfileEntity profile = profileRepository.findByUserId(userId)
                .orElseThrow(() -> AppException.notFound("Profile not found"));
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> AppException.notFound("Profile not found"));
        return toProfileWithAuth(profile, user);
    }

    @Transactional
    public UserProfileEntity createProfile(String userId, String displayName, String bio, String avatar) {
        if (profileRepository.existsByUserId(userId)) {
            throw AppException.conflict("Profile already exists");
        }
        UserProfileEntity profile = UserProfileEntity.builder()
                .userId(userId)
                .displayName(displayName)
                .bio(bio)
                .avatar(avatar)
                .build();
        return profileRepository.save(profile);
    }

    @Transactional
    public UserProfileEntity updateProfile(String targetUserId, String requestingUserId, String displayName, String bio, String avatar) {
        if (!targetUserId.equals(requestingUserId)) {
            throw AppException.forbidden("Forbidden");
        }
        UserProfileEntity profile = profileRepository.findByUserId(targetUserId)
                .orElseThrow(() -> AppException.notFound("Profile not found"));

        if (displayName != null) profile.setDisplayName(displayName);
        if (bio != null) profile.setBio(bio);
        if (avatar != null) profile.setAvatar(avatar);
        profile.setLastActiveAt(java.time.OffsetDateTime.now());

        return profileRepository.save(profile);
    }

    public Map<String, Object> getAllProfiles(String cursorStr, String search) {
        if (search != null && !search.isEmpty()) {
            search = com.easyessay.domain.essay.service.EssayService.goTrimSpace(search);
            if (search.codePointCount(0, search.length()) > 50) search = search.substring(0, search.offsetByCodePoints(0, 50));
        }
        if (search != null && search.isEmpty()) search = null;
        int limit = 20;
        List<UserProfileEntity> profiles;

        if (cursorStr != null && !cursorStr.isEmpty()) {
            try {
                String decoded = new String(Base64.getDecoder().decode(cursorStr), java.nio.charset.StandardCharsets.UTF_8);
                var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                var node = mapper.readTree(decoded);
                int cursorEssays = node.path("totalEssays").asInt(0);
                String cursorId = node.path("id").asText("");
                profiles = profileRepository.findAllProfilesAfterCursor(search, cursorEssays, cursorId, PageRequest.of(0, limit));
            } catch (Exception e) {
                profiles = profileRepository.findAllProfiles(search, PageRequest.of(0, limit));
            }
        } else {
            profiles = profileRepository.findAllProfiles(search, PageRequest.of(0, limit));
        }

        List<Map<String, Object>> data = profiles.stream().map(p -> {
            UserEntity user = userRepository.findById(p.getUserId()).orElse(null);
            return toProfileWithAuth(p, user);
        }).toList();

        String nextCursor = null;
        if (profiles.size() == limit) {
            UserProfileEntity last = profiles.get(profiles.size() - 1);
            try {
                var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                Map<String, Object> cursorData = new LinkedHashMap<>();
                cursorData.put("totalEssays", last.getTotalEssays());
                cursorData.put("id", last.getId());
                String json = mapper.writeValueAsString(cursorData);
                nextCursor = Base64.getEncoder().encodeToString(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (Exception ignored) {}
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", data);
        result.put("nextCursor", nextCursor);
        return result;
    }

    private Map<String, Object> toProfileWithAuth(UserProfileEntity p, UserEntity u) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", p.getId());
        map.put("userId", p.getUserId());
        map.put("displayName", p.getDisplayName());
        if (p.getBio() != null) map.put("bio", p.getBio());
        if (p.getAvatar() != null) map.put("avatar", p.getAvatar());
        map.put("totalEssays", p.getTotalEssays());
        map.put("totalWords", p.getTotalWords());
        map.put("averageScore", p.getAverageScore());
        map.put("streak", p.getStreak());
        map.put("level", p.getLevel());
        map.put("experience", p.getExperience());
        map.put("joinedAt", p.getJoinedAt());
        map.put("lastActiveAt", p.getLastActiveAt());
        map.put("username", u != null ? u.getUsername() : null);
        return map;
    }
}
