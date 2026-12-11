package com.easyessay.controller;

import com.easyessay.domain.user.entity.FriendshipEntity;
import com.easyessay.domain.user.service.FriendshipService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/friendships")
@RequiredArgsConstructor
public class FriendshipController {

    private static final Set<String> VALID_STATUSES = Set.of("pending", "accepted", "rejected");

    private final FriendshipService friendshipService;
    private final ObjectMapper objectMapper;

    @GetMapping("/{userId}")
    public ResponseEntity<?> getFriendships(@PathVariable String userId,
                                             @RequestParam(required = false) String status,
                                             Authentication auth) {
        String requestingUserId = (String) auth.getPrincipal();
        return ResponseEntity.ok(friendshipService.getFriendships(userId, requestingUserId, status));
    }

    @PostMapping
    public ResponseEntity<?> createFriendRequest(@RequestBody(required = false) String rawBody, Authentication auth) {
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
                    "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.CreateFriendshipRequest"));
        }
        String addresseeId = node.isObject() ? jsonStr(node, "addresseeId") : "";
        if (addresseeId.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Validation Error",
                    "errors", List.of(Map.of("field", "AddresseeID", "message", "Este campo é obrigatório"))));
        }
        String requesterId = (String) auth.getPrincipal();
        FriendshipEntity friendship = friendshipService.createFriendRequest(requesterId, addresseeId);
        return ResponseEntity.status(HttpStatus.CREATED).body(friendship);
    }

    @PutMapping("/{friendshipId}")
    public ResponseEntity<?> updateFriendship(@PathVariable String friendshipId,
                                               @RequestBody(required = false) String rawBody, Authentication auth) {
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
                    "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.UpdateFriendshipRequest"));
        }
        String status = node.isObject() ? jsonStr(node, "status") : "";
        if (status.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Validation Error",
                    "errors", List.of(Map.of("field", "Status", "message", "Este campo é obrigatório"))));
        }
        if (!VALID_STATUSES.contains(status)) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Validation Error",
                    "errors", List.of(Map.of("field", "Status", "message", "Erro de validação (oneof)"))));
        }
        String userId = (String) auth.getPrincipal();
        FriendshipEntity friendship = friendshipService.updateFriendshipStatus(friendshipId, userId, status);
        return ResponseEntity.ok(friendship);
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
}
