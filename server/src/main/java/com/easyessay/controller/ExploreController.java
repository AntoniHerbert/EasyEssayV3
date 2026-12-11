package com.easyessay.controller;

import com.easyessay.domain.community.service.CommunityService;
import com.easyessay.domain.explore.service.ExploreService;
import com.easyessay.domain.user.entity.UserProfileEntity;
import com.easyessay.domain.user.repository.UserProfileRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/explore")
@RequiredArgsConstructor
public class ExploreController {

    private final ExploreService exploreService;
    private final UserProfileRepository profileRepository;
    private final CommunityService communityService;
    private final ObjectMapper objectMapper;

    private String getUserId(Authentication auth) { return auth != null ? (String) auth.getPrincipal() : null; }

    @GetMapping
    public ResponseEntity<?> getFeed(@RequestParam(required = false) String type,
                                      @RequestParam(required = false) String authorId,
                                      @RequestParam(required = false) String limit,
                                      @RequestParam(required = false) String cursor,
                                      @RequestParam(required = false) String q,
                                      Authentication auth) {
        int lim = 20;
        try {
            int parsed = Integer.parseInt(limit);
            if (parsed > 0) lim = parsed;
        } catch (Exception ignored) {
        }
        return ResponseEntity.ok(exploreService.getFeed(getUserId(auth), emptyToNull(type), emptyToNull(authorId), lim, cursor, emptyToNull(q)));
    }

    @GetMapping("/saved")
    public ResponseEntity<?> getSaved(Authentication auth) {
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("items", exploreService.getSavedItems(getUserId(auth)));
        result.put("nextCursor", null);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getItem(@PathVariable String id, Authentication auth) {
        return ResponseEntity.ok(exploreService.getItem(id, getUserId(auth)));
    }

    @PostMapping
    public ResponseEntity<?> createItem(@RequestBody(required = false) String rawBody, Authentication auth) {
        JsonNode node;
        try {
            node = parseObject(rawBody, "handler.CreateExploreItemRequest");
        } catch (BindError e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", e.getMessage()));
        }

        String type = jsonStr(node, "type");
        String title = jsonStr(node, "title");
        String subtitle = jsonPtrStr(node, "subtitle");
        String language = jsonPtrStr(node, "language");
        JsonNode payloadNode = field(node, "payload");
        Map<String, Object> payload = (payloadNode != null && payloadNode.isObject())
                ? objectMapper.convertValue(payloadNode, new TypeReference<Map<String, Object>>() {})
                : null;

        List<Map<String, String>> errors = new ArrayList<>();
        if (type.isEmpty()) errors.add(Map.of("field", "Type", "message", "Este campo é obrigatório"));
        if (title.isEmpty()) errors.add(Map.of("field", "Title", "message", "Este campo é obrigatório"));
        if (payload == null) errors.add(Map.of("field", "Payload", "message", "Este campo é obrigatório"));
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Validation Error", "errors", errors));
        }

        String userId = getUserId(auth);
        String authorName = profileRepository.findByUserId(userId)
                .map(UserProfileEntity::getDisplayName)
                .filter(n -> n != null && !n.isEmpty())
                .orElse("Anonymous");
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(exploreService.createItem(userId, authorName,
                    type, title, subtitle, payload, language));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", "Failed to create item"));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteItem(@PathVariable String id, Authentication auth) {
        exploreService.deleteItem(id, getUserId(auth));
        return ResponseEntity.ok(Map.of("message", "Item deleted"));
    }

    @PostMapping("/{id}/like")
    public ResponseEntity<?> toggleLike(@PathVariable String id, Authentication auth) {
        exploreService.getItem(id, null);
        return ResponseEntity.ok(exploreService.toggleLike(id, getUserId(auth)));
    }

    @PostMapping("/{id}/save")
    public ResponseEntity<?> toggleSave(@PathVariable String id, Authentication auth) {
        exploreService.getItem(id, null);
        return ResponseEntity.ok(exploreService.toggleSave(id, getUserId(auth)));
    }

    @PostMapping("/{id}/submissions")
    public ResponseEntity<?> createSubmission(@PathVariable String id,
                                               @RequestBody(required = false) String rawBody, Authentication auth) {
        JsonNode node;
        try {
            node = parseObject(rawBody, "handler.CreateSubmissionRequest");
        } catch (BindError e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", e.getMessage()));
        }
        String essayTitle = jsonStr(node, "title");
        String essayContent = jsonStr(node, "content");
        List<Map<String, String>> errors = new ArrayList<>();
        if (essayTitle.isEmpty()) errors.add(Map.of("field", "Title", "message", "Este campo é obrigatório"));
        if (essayContent.isEmpty()) errors.add(Map.of("field", "Content", "message", "Este campo é obrigatório"));
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Validation Error", "errors", errors));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(
                communityService.createSubmission(getUserId(auth), id, "explore", essayTitle, essayContent));
    }

    private static final class BindError extends Exception {
        BindError(String msg) { super(msg); }
    }

    private JsonNode parseObject(String rawBody, String goType) throws BindError {
        if (rawBody == null || rawBody.isBlank()) throw new BindError("EOF");
        JsonNode node;
        try {
            node = objectMapper.readTree(rawBody);
        } catch (Exception e) {
            throw new BindError(String.valueOf(e.getMessage()));
        }
        if (node == null || node.isMissingNode()) throw new BindError("EOF");
        if (node.isNull()) return objectMapper.createObjectNode();
        if (!node.isObject()) throw new BindError("json: cannot unmarshal " + goJsonType(node) + " into Go value of type " + goType);
        return node;
    }

    private static String goJsonType(JsonNode n) {
        if (n.isNumber()) return "number";
        if (n.isBoolean()) return "bool";
        if (n.isArray()) return "array";
        if (n.isObject()) return "object";
        if (n.isTextual()) return "string";
        return "value";
    }

    private static JsonNode field(JsonNode obj, String name) {
        JsonNode v = obj.get(name);
        if (v != null) return v;
        for (Iterator<String> it = obj.fieldNames(); it.hasNext(); ) {
            String k = it.next();
            if (k.equalsIgnoreCase(name)) return obj.get(k);
        }
        return null;
    }

    private static String jsonStr(JsonNode obj, String name) {
        JsonNode v = field(obj, name);
        if (v == null || v.isNull()) return "";
        return v.isTextual() ? v.textValue() : v.toString();
    }

    private static String jsonPtrStr(JsonNode obj, String name) {
        JsonNode v = field(obj, name);
        if (v == null || v.isNull()) return null;
        return v.isTextual() ? v.textValue() : v.toString();
    }

    private static String emptyToNull(String s) { return (s == null || s.isEmpty()) ? null : s; }
}
