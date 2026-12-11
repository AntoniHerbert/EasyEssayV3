package com.easyessay.controller;

import com.easyessay.domain.essay.service.ReviewService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class PeerReviewController {

    private final ReviewService reviewService;
    private final ObjectMapper objectMapper;

    @GetMapping("/api/essays/{essayId}/peer-reviews")
    public ResponseEntity<?> getReviews(@PathVariable String essayId,
                                         @RequestParam(required = false) String cursor) {
        return ResponseEntity.ok(reviewService.getReviewsByEssayId(essayId, cursor));
    }

    @PostMapping("/api/essays/{essayId}/peer-reviews")
    public ResponseEntity<?> createReview(@PathVariable String essayId,
                                           @RequestBody(required = false) String rawBody, Authentication auth) {
        if (rawBody == null || rawBody.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
        }
        JsonNode node;
        try {
            node = objectMapper.readTree(rawBody);
            if (node == null || node.isMissingNode()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            if (!node.isObject() && !node.isNull()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type essay.CreatePeerReviewInput"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }
        Map<String, Object> body = node.isNull() ? Map.of()
                : objectMapper.convertValue(node, new TypeReference<Map<String, Object>>() {});
        if (body == null) body = Map.of();

        String userId = (String) auth.getPrincipal();
        Map<String, Object> result = reviewService.createReview(essayId, userId, body);
        boolean isNew = Boolean.TRUE.equals(result.get("isNew"));
        if (isNew) {
            return ResponseEntity.status(HttpStatus.CREATED).body(result.get("review"));
        }
        return ResponseEntity.ok(result.get("review"));
    }

    @PatchMapping("/api/peer-reviews/{reviewId}")
    public ResponseEntity<?> updateReview(@PathVariable String reviewId,
                                           @RequestBody(required = false) String rawBody,
                                           Authentication auth) {
        if (rawBody == null || rawBody.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
        }
        JsonNode node;
        try {
            node = objectMapper.readTree(rawBody);
            if (node == null || node.isMissingNode()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            if (!node.isObject() && !node.isNull()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type essay.UpdatePeerReviewInput"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }

        Map<String, Object> body = node.isNull() ? Map.of()
                : objectMapper.convertValue(node, new TypeReference<Map<String, Object>>() {});
        if (body == null) body = Map.of();

        String userId = (String) auth.getPrincipal();
        return ResponseEntity.ok(reviewService.updateReview(reviewId, userId, body));
    }

    @PostMapping("/api/peer-reviews/{reviewId}/corrections")
    public ResponseEntity<?> addCorrection(@PathVariable String reviewId,
                                            @RequestBody(required = false) String rawBody,
                                            Authentication auth) {
        if (rawBody == null || rawBody.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
        }
        JsonNode node;
        try {
            node = objectMapper.readTree(rawBody);
            if (node == null || node.isMissingNode()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            if (!node.isObject() && !node.isNull()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type essay.AddCorrectionInput"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }

        Map<String, Object> body = node.isNull() ? Map.of()
                : objectMapper.convertValue(node, new TypeReference<Map<String, Object>>() {});
        if (body == null) body = Map.of();

        String userId = (String) auth.getPrincipal();
        return ResponseEntity.ok(reviewService.addCorrection(reviewId, userId, body));
    }

    @GetMapping("/api/peer-reviews/{reviewId}/likes")
    public ResponseEntity<?> getLikeStatus(@PathVariable String reviewId, Authentication auth) {
        String userId = auth != null ? (String) auth.getPrincipal() : null;
        return ResponseEntity.ok(reviewService.getLikeStatus(reviewId, userId));
    }

    @PostMapping("/api/peer-reviews/{reviewId}/likes")
    public ResponseEntity<?> toggleLike(@PathVariable String reviewId, Authentication auth) {
        String userId = (String) auth.getPrincipal();
        return ResponseEntity.ok(reviewService.toggleLike(reviewId, userId));
    }

    private static String goJsonType(JsonNode n) {
        if (n.isNumber()) return "number";
        if (n.isBoolean()) return "bool";
        if (n.isArray()) return "array";
        if (n.isObject()) return "object";
        if (n.isTextual()) return "string";
        return "value";
    }
}
