package com.easyessay.controller;

import com.easyessay.domain.community.service.CommunityService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.*;

@RestController
@RequiredArgsConstructor
public class CommunityController {

    private final CommunityService communityService;
    private final ObjectMapper objectMapper;

    private String getUserId(Authentication auth) { return auth != null ? (String) auth.getPrincipal() : null; }

    @GetMapping("/api/communities")
    public ResponseEntity<?> list(@RequestParam(required = false) String q,
                                   @RequestParam(required = false) String userId,
                                   @RequestParam(required = false) String cursor,
                                   @RequestParam(required = false) String limit, Authentication auth) {
        int lim = 20;
        try {
            int parsed = Integer.parseInt(limit);
            if (parsed > 0) lim = parsed;
        } catch (Exception ignored) {
        }
        return ResponseEntity.ok(communityService.getCommunities(q, userId, cursor, lim, getUserId(auth)));
    }

    @GetMapping("/api/communities/{id}")
    public ResponseEntity<?> get(@PathVariable String id, Authentication auth) {
        return ResponseEntity.ok(communityService.getCommunity(id, getUserId(auth)));
    }

    @PostMapping("/api/communities")
    public ResponseEntity<?> create(@RequestBody(required = false) String rawBody, Authentication auth) {
        JsonNode node;
        try {
            if (rawBody == null || rawBody.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            node = objectMapper.readTree(rawBody);
            if (node == null || node.isMissingNode()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            if (!node.isObject() && !node.isNull()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.CreateCommunityRequest"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }

        String name = jsonStr(node, "name");
        String description = jsonPtrStr(node, "description");
        Boolean isPublic = jsonBool(node, "isPublic");

        List<Map<String, String>> errors = new ArrayList<>();
        if (name.isEmpty()) errors.add(Map.of("field", "Name", "message", "Este campo é obrigatório"));
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Validation Error", "errors", errors));
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(communityService.createCommunity(getUserId(auth),
                name, description, isPublic));
    }

    @PutMapping("/api/communities/{id}")
    public ResponseEntity<?> update(@PathVariable String id, @RequestBody(required = false) String rawBody, Authentication auth) {
        JsonNode node;
        try {
            if (rawBody == null || rawBody.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            node = objectMapper.readTree(rawBody);
            if (node == null || node.isMissingNode()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            if (!node.isObject() && !node.isNull()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.UpdateCommunityRequest"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }

        String name = jsonPtrStr(node, "name");
        String description = jsonPtrStr(node, "description");
        Boolean isPublic = jsonBool(node, "isPublic");

        return ResponseEntity.ok(communityService.updateCommunity(id, getUserId(auth),
                name, description, isPublic));
    }

    @DeleteMapping("/api/communities/{id}")
    public ResponseEntity<?> delete(@PathVariable String id, Authentication auth) {
        communityService.deleteCommunity(id, getUserId(auth));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/communities/{id}/members")
    public ResponseEntity<?> getMembers(@PathVariable String id) { return ResponseEntity.ok(communityService.getMembers(id)); }

    @GetMapping("/api/user/communities")
    public ResponseEntity<?> getUserCommunities(Authentication auth) { return ResponseEntity.ok(communityService.getUserCommunities(getUserId(auth))); }

    @PostMapping("/api/communities/{id}/join")
    public ResponseEntity<?> join(@PathVariable String id, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(communityService.joinCommunity(id, getUserId(auth)));
    }

    @PostMapping("/api/communities/{id}/leave")
    public ResponseEntity<?> leave(@PathVariable String id, Authentication auth) {
        communityService.leaveCommunity(id, getUserId(auth));
        return ResponseEntity.ok(Map.of("message", "Left community"));
    }

    @PostMapping("/api/communities/{id}/transfer-leadership")
    public ResponseEntity<?> transfer(@PathVariable String id, @RequestBody(required = false) String rawBody, Authentication auth) {
        JsonNode node;
        try {
            if (rawBody == null || rawBody.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            node = objectMapper.readTree(rawBody);
            if (node == null || node.isMissingNode()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            if (!node.isObject() && !node.isNull()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.TransferLeadershipRequest"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }

        String newLeaderId = jsonStr(node, "newLeaderId");

        List<Map<String, String>> errors = new ArrayList<>();
        if (newLeaderId.isEmpty()) errors.add(Map.of("field", "NewLeaderID", "message", "Este campo é obrigatório"));
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Validation Error", "errors", errors));
        }

        communityService.transferLeadership(id, getUserId(auth), newLeaderId);
        return ResponseEntity.ok(Map.of("message", "Leadership transferred successfully"));
    }

    @PostMapping("/api/communities/{id}/members/{userId}/promote")
    public ResponseEntity<?> promoteMember(@PathVariable String id, @PathVariable String userId, Authentication auth) {
        return ResponseEntity.ok(communityService.updateMemberRole(id, getUserId(auth), userId, "leader"));
    }

    @PostMapping("/api/communities/{id}/members/{userId}/demote")
    public ResponseEntity<?> demoteMember(@PathVariable String id, @PathVariable String userId, Authentication auth) {
        return ResponseEntity.ok(communityService.updateMemberRole(id, getUserId(auth), userId, "member"));
    }

    @GetMapping("/api/communities/{id}/join-requests")
    public ResponseEntity<?> getRequests(@PathVariable String id, Authentication auth) {
        return ResponseEntity.ok(communityService.getJoinRequests(id, getUserId(auth)));
    }

    @GetMapping("/api/user/pending-requests")
    public ResponseEntity<?> getPendingRequests(Authentication auth) {
        return ResponseEntity.ok(communityService.getUserPendingRequests(getUserId(auth)));
    }

    @PostMapping("/api/communities/{id}/join-requests/{requestId}/{action}")
    public ResponseEntity<?> respondRequest(@PathVariable String id, @PathVariable String requestId,
                                             @PathVariable String action, Authentication auth) {
        if (!"approve".equals(action) && !"reject".equals(action)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid action"));
        }
        return ResponseEntity.ok(communityService.respondJoinRequest(id, getUserId(auth), requestId, action));
    }

    @GetMapping("/api/topics/{topicId}")
    public ResponseEntity<?> getTopic(@PathVariable String topicId) { return ResponseEntity.ok(communityService.getTopic(topicId)); }

    @GetMapping("/api/communities/{id}/topics")
    public ResponseEntity<?> getTopics(@PathVariable String id) { return ResponseEntity.ok(communityService.getCommunityTopics(id)); }

    @PostMapping("/api/communities/{id}/topics")
    public ResponseEntity<?> createTopic(@PathVariable String id, @RequestBody(required = false) String rawBody, Authentication auth) {
        JsonNode node;
        try {
            if (rawBody == null || rawBody.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            node = objectMapper.readTree(rawBody);
            if (node == null || node.isMissingNode()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            if (!node.isObject() && !node.isNull()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.CreateTopicRequest"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }

        String title = jsonStr(node, "title");
        String description = jsonPtrStr(node, "description");
        Boolean isActive = jsonBool(node, "isActive");
        String deadlineStr = jsonOptStr(node, "deadline");

        List<Map<String, String>> errors = new ArrayList<>();
        if (title.isEmpty()) errors.add(Map.of("field", "Title", "message", "Este campo é obrigatório"));
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Validation Error", "errors", errors));
        }

        OffsetDateTime deadline = parseDeadline(deadlineStr);

        return ResponseEntity.status(HttpStatus.CREATED).body(communityService.createTopic(getUserId(auth), id,
                title, description, isActive, deadline));
    }

    private static OffsetDateTime parseDeadline(String deadlineStr) {
        if (deadlineStr == null || deadlineStr.isEmpty()) return null;
        try {
            return java.time.LocalDate.parse(deadlineStr).atStartOfDay().atOffset(java.time.ZoneOffset.UTC);
        } catch (Exception ignored) {
        }
        try {
            return OffsetDateTime.parse(deadlineStr);
        } catch (Exception ignored) {
        }
        return null;
    }

    @PatchMapping("/api/topics/{topicId}")
    public ResponseEntity<?> updateTopic(@PathVariable String topicId, @RequestBody(required = false) String rawBody, Authentication auth) {
        JsonNode node;
        try {
            if (rawBody == null || rawBody.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            node = objectMapper.readTree(rawBody);
            if (node == null || node.isMissingNode()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            if (!node.isObject() && !node.isNull()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.UpdateTopicRequest"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }

        String title = jsonPtrStr(node, "title");
        String description = jsonPtrStr(node, "description");
        Boolean isActive = jsonBool(node, "isActive");
        String deadlineStr = jsonOptStr(node, "deadline");

        OffsetDateTime deadline = parseDeadline(deadlineStr);

        return ResponseEntity.ok(communityService.updateTopic(topicId, getUserId(auth),
                title, description, isActive, deadline));
    }

    @GetMapping("/api/topics/{topicId}/submissions")
    public ResponseEntity<?> getSubmissions(@PathVariable String topicId) {
        return ResponseEntity.ok(communityService.getTopicSubmissions(topicId, "community"));
    }

    @PostMapping("/api/topics/{topicId}/submissions")
    public ResponseEntity<?> createSubmission(@PathVariable String topicId,
                                               @RequestBody(required = false) String rawBody, Authentication auth) {
        JsonNode node;
        try {
            if (rawBody == null || rawBody.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            node = objectMapper.readTree(rawBody);
            if (node == null || node.isMissingNode()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            if (!node.isObject() && !node.isNull()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.CreateSubmissionRequest"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }

        String essayTitle = jsonStr(node, "title");
        String essayContent = jsonStr(node, "content");

        List<Map<String, String>> errors = new ArrayList<>();
        if (essayTitle.isEmpty()) errors.add(Map.of("field", "Title", "message", "Este campo é obrigatório"));
        if (essayContent.isEmpty()) errors.add(Map.of("field", "Content", "message", "Este campo é obrigatório"));
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Validation Error", "errors", errors));
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(communityService.createSubmission(getUserId(auth), topicId, "community", essayTitle, essayContent));
    }

    @PatchMapping("/api/submissions/{submissionId}/review")
    public ResponseEntity<?> markReviewed(@PathVariable String submissionId, Authentication auth) {
        return ResponseEntity.ok(communityService.markSubmissionReviewed(submissionId, getUserId(auth)));
    }

    private static String goJsonType(JsonNode n) {
        if (n.isNumber()) return "number";
        if (n.isBoolean()) return "bool";
        if (n.isArray()) return "array";
        if (n.isObject()) return "object";
        if (n.isTextual()) return "string";
        return "value";
    }

    private String jsonStr(JsonNode obj, String field) {
        if (obj == null || obj.isNull()) return "";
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

    private String jsonOptStr(JsonNode obj, String field) {
        String s = jsonStr(obj, field);
        return s.isEmpty() ? null : s;
    }

    private String jsonPtrStr(JsonNode obj, String field) {
        if (obj == null || obj.isNull()) return null;
        JsonNode v = obj.get(field);
        if (v == null) {
            for (Iterator<String> it = obj.fieldNames(); it.hasNext(); ) {
                String k = it.next();
                if (k.equalsIgnoreCase(field)) { v = obj.get(k); break; }
            }
        }
        if (v == null || v.isNull()) return null;
        return v.isTextual() ? v.textValue() : v.toString();
    }

    private Boolean jsonBool(JsonNode obj, String field) {
        if (obj == null || obj.isNull()) return null;
        JsonNode v = obj.get(field);
        if (v == null) {
            for (Iterator<String> it = obj.fieldNames(); it.hasNext(); ) {
                String k = it.next();
                if (k.equalsIgnoreCase(field) && obj.get(field) == null) { v = obj.get(k); break; }
            }
        }
        if (v == null || v.isNull()) return null;
        if (v.isBoolean()) return v.booleanValue();
        return null;
    }
}
