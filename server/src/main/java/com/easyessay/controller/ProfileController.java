package com.easyessay.controller;

import com.easyessay.domain.user.entity.UserProfileEntity;
import com.easyessay.domain.user.service.ProfileService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;
    private final ObjectMapper objectMapper;

    @GetMapping("/api/profiles")
    public ResponseEntity<?> getAllProfiles(@RequestParam(required = false) String cursor,
                                            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(profileService.getAllProfiles(cursor, q));
    }

    @GetMapping("/api/users")
    public ResponseEntity<?> getAllUsers(@RequestParam(required = false) String cursor,
                                         @RequestParam(required = false) String q) {
        return ResponseEntity.ok(profileService.getAllProfiles(cursor, q));
    }

    @GetMapping("/api/profile/{userId}")
    public ResponseEntity<?> getProfile(@PathVariable String userId, Authentication auth) {
        String resolvedId = "me".equals(userId) && auth != null ? (String) auth.getPrincipal() : userId;
        return ResponseEntity.ok(profileService.getProfileByUserId(resolvedId));
    }

    @PostMapping("/api/profile")
    public ResponseEntity<?> createProfile(@RequestBody(required = false) String rawBody, Authentication auth) {
        if (rawBody == null || rawBody.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
        }
        JsonNode node;
        try {
            node = objectMapper.readTree(rawBody);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", e.getMessage() != null ? e.getMessage() : "Invalid JSON"));
        }
        if (node == null || node.isMissingNode()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
        }
        if (!node.isObject() && !node.isNull()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                    "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.CreateProfileRequest"));
        }

        String displayName = node.isObject() ? jsonStr(node, "displayName") : "";
        if (displayName.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Validation Error",
                    "errors", List.of(Map.of("field", "DisplayName", "message", "Este campo é obrigatório"))));
        }

        String bio = jsonOptStr(node, "bio");
        String avatar = jsonOptStr(node, "avatar");

        String userId = (String) auth.getPrincipal();
        UserProfileEntity profile = profileService.createProfile(userId, displayName, bio, avatar);
        return ResponseEntity.status(HttpStatus.CREATED).body(profile);
    }

    @PutMapping("/api/profile/{userId}")
    public ResponseEntity<?> updateProfile(@PathVariable String userId,
                                           @RequestBody(required = false) String rawBody,
                                           Authentication auth) {
        if (rawBody == null || rawBody.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
        }
        JsonNode node;
        try {
            node = objectMapper.readTree(rawBody);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", e.getMessage() != null ? e.getMessage() : "Invalid JSON"));
        }
        if (node == null || node.isMissingNode()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
        }
        if (!node.isObject() && !node.isNull()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                    "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.UpdateProfileRequest"));
        }

        String displayName = jsonOptStr(node, "displayName");
        String bio = jsonOptStr(node, "bio");
        String avatar = jsonOptStr(node, "avatar");

        String requestingUserId = (String) auth.getPrincipal();
        String resolvedId = "me".equals(userId) ? requestingUserId : userId;
        UserProfileEntity profile = profileService.updateProfile(resolvedId, requestingUserId, displayName, bio, avatar);
        return ResponseEntity.ok(profile);
    }

    private static String goJsonType(JsonNode n) {
        if (n.isNumber()) return "number";
        if (n.isBoolean()) return "bool";
        if (n.isArray()) return "array";
        if (n.isObject()) return "object";
        if (n.isTextual()) return "string";
        return "value";
    }

    private static String jsonStr(JsonNode obj, String field) {
        JsonNode v = obj.get(field);
        if (v != null && !v.isNull()) return v.isTextual() ? v.textValue() : v.toString();
        for (Iterator<String> it = obj.fieldNames(); it.hasNext(); ) {
            String k = it.next();
            if (k.equalsIgnoreCase(field) && obj.get(field) == null) {
                JsonNode fv = obj.get(k);
                if (fv != null && !fv.isNull()) return fv.isTextual() ? fv.textValue() : fv.toString();
            }
        }
        return "";
    }

    private static String jsonOptStr(JsonNode obj, String field) {
        if (obj == null || !obj.isObject()) return null;
        JsonNode v = obj.get(field);
        if (v == null) {
            for (Iterator<String> it = obj.fieldNames(); it.hasNext(); ) {
                String k = it.next();
                if (k.equalsIgnoreCase(field) && obj.get(field) == null) {
                    v = obj.get(k);
                    break;
                }
            }
        }
        if (v == null || v.isNull()) return null;
        return v.isTextual() ? v.textValue() : v.toString();
    }
}
