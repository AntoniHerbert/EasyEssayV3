package com.easyessay.controller;

import com.easyessay.domain.essay.entity.EssayEntity;
import com.easyessay.domain.essay.service.AIService;
import com.easyessay.domain.essay.service.EssayService;
import com.easyessay.domain.essay.service.LikeService;
import com.easyessay.exception.AppException;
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
@RequestMapping("/api/essays")
@RequiredArgsConstructor
public class EssayController {

    private final EssayService essayService;
    private final LikeService likeService;
    private final AIService aiService;
    private final ObjectMapper objectMapper;
    private final com.easyessay.domain.user.repository.UserProfileRepository profileRepository;

    @GetMapping
    public ResponseEntity<?> getEssays(
            @RequestParam(required = false) String authorId,
            @RequestParam(required = false) String excludeAuthorId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String communityId,
            @RequestParam(required = false) String topicId,
            @RequestParam(required = false) String isPublic,
            Authentication auth) {
        String userId = auth != null ? (String) auth.getPrincipal() : null;
        Boolean isPublicFilter = (isPublic != null && !isPublic.isEmpty()) ? "true".equals(isPublic) : null;
        return ResponseEntity.ok(essayService.getEssays(isPublicFilter, emptyToNull(authorId), emptyToNull(excludeAuthorId), emptyToNull(q),
                cursor, emptyToNull(status), emptyToNull(communityId), emptyToNull(topicId), userId));
    }

    private static String emptyToNull(String s) { return (s == null || s.isEmpty()) ? null : s; }

    @GetMapping("/{id}")
    public ResponseEntity<?> getEssay(@PathVariable String id, Authentication auth) {
        String userId = auth != null ? (String) auth.getPrincipal() : "";
        return ResponseEntity.ok(essayService.getEssay(id, userId));
    }

    @PostMapping
    public ResponseEntity<?> createEssay(@RequestBody(required = false) String rawBody, Authentication auth) {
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
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.CreateEssayRequest"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }

        String title = jsonStr(node, "title");
        String content = jsonStr(node, "content");

        List<Map<String, String>> errors = new ArrayList<>();
        if (title.isEmpty()) {
            errors.add(Map.of("field", "Title", "message", "Este campo é obrigatório"));
        }
        if (content.isEmpty()) {
            errors.add(Map.of("field", "Content", "message", "Este campo é obrigatório"));
        }
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Validation Error",
                    "errors", errors
            ));
        }

        boolean isPublic = false;
        JsonNode pubNode = getField(node, "isPublic");
        if (pubNode != null && !pubNode.isNull()) {
            isPublic = pubNode.asBoolean();
        }

        String essayType = getOptStr(node, "essayType");
        String rubricName = getOptStr(node, "rubricName");

        List<Map<String, Object>> rubric = null;
        JsonNode rubricNode = getField(node, "rubric");
        if (rubricNode != null && !rubricNode.isNull() && rubricNode.isArray()) {
            rubric = objectMapper.convertValue(rubricNode, new TypeReference<List<Map<String, Object>>>() {});
        }

        String userId = (String) auth.getPrincipal();
        EssayEntity essay = essayService.createEssay(userId, title, content, isPublic, essayType, rubricName, rubric);
        return ResponseEntity.status(HttpStatus.CREATED).body(essay);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateEssay(@PathVariable String id,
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
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.UpdateEssayRequest"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }

        String title = getOptStr(node, "title");
        String content = getOptStr(node, "content");

        Boolean isPublic = null;
        JsonNode pubNode = getField(node, "isPublic");
        if (pubNode != null && !pubNode.isNull()) {
            isPublic = pubNode.asBoolean();
        }

        String essayType = getOptStr(node, "essayType");
        String rubricName = getOptStr(node, "rubricName");

        List<Map<String, Object>> rubric = null;
        JsonNode rubricNode = getField(node, "rubric");
        if (rubricNode != null && !rubricNode.isNull() && rubricNode.isArray()) {
            rubric = objectMapper.convertValue(rubricNode, new TypeReference<List<Map<String, Object>>>() {});
        }

        String userId = (String) auth.getPrincipal();
        EssayEntity essay = essayService.updateEssay(id, userId, title, content, isPublic, essayType, rubricName, rubric);
        return ResponseEntity.ok(essay);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteEssay(@PathVariable String id, Authentication auth) {
        essayService.deleteEssay(id, (String) auth.getPrincipal());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/likes")
    public ResponseEntity<?> getLikes(@PathVariable String id, Authentication auth) {
        String userId = auth != null ? (String) auth.getPrincipal() : null;
        return ResponseEntity.ok(likeService.getLikesData(id, userId));
    }

    @PostMapping("/{id}/like")
    public ResponseEntity<?> toggleLike(@PathVariable String id, Authentication auth) {
        return ResponseEntity.ok(likeService.toggleLike(id, (String) auth.getPrincipal()));
    }

    @PostMapping("/{id}/analyze")
    public ResponseEntity<?> analyzeEssay(@PathVariable String id,
                                           @RequestBody(required = false) String rawBody) {
        if (rawBody == null || rawBody.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
        }
        String language = "";
        try {
            JsonNode node = objectMapper.readTree(rawBody);
            if (node == null || node.isMissingNode()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", "EOF"));
            }
            if (node.isObject()) {
                JsonNode lang = node.get("language");
                if (lang == null) {
                    for (Iterator<String> it = node.fieldNames(); it.hasNext(); ) {
                        String k = it.next();
                        if (k.equalsIgnoreCase("language")) { lang = node.get(k); break; }
                    }
                }
                if (lang != null && !lang.isNull()) {
                    if (!lang.isTextual()) {
                        return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                                "error", "json: cannot unmarshal " + goJsonType(lang) + " into Go struct field AnalyzeRequest.language of type string"));
                    }
                    language = lang.textValue();
                }
            } else if (!node.isNull()) {
                return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data",
                        "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.AnalyzeRequest"));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid Request Data", "error", String.valueOf(e.getMessage())));
        }
        if (language.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Validation Error",
                    "errors", List.of(Map.of("field", "Language", "message", "Este campo é obrigatório"))));
        }

        try {
            var review = aiService.analyzeEssay(id, language);
            Map<String, Object> body = objectMapper.convertValue(review, new TypeReference<LinkedHashMap<String, Object>>() {});
            String displayName = profileRepository.findByUserId(review.getReviewerId())
                    .map(com.easyessay.domain.user.entity.UserProfileEntity::getDisplayName).orElse(null);
            body.put("reviewerName", (displayName != null && !displayName.isEmpty()) ? displayName
                    : ("AI".equals(review.getReviewerId()) ? "AI Assistant" : "Anonymous"));
            return ResponseEntity.ok(body);
        } catch (AppException e) {
            if (e.getStatus() == HttpStatus.NOT_FOUND) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Essay not found"));
            }
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Falha na análise de IA"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Falha na análise de IA"));
        }
    }

    private static String goJsonType(JsonNode n) {
        if (n.isNumber()) return "number";
        if (n.isBoolean()) return "bool";
        if (n.isArray()) return "array";
        if (n.isObject()) return "object";
        if (n.isTextual()) return "string";
        return "value";
    }

    private static JsonNode getField(JsonNode obj, String field) {
        if (obj == null || !obj.isObject()) return null;
        JsonNode v = obj.get(field);
        if (v != null) return v;
        for (Iterator<String> it = obj.fieldNames(); it.hasNext(); ) {
            String k = it.next();
            if (k.equalsIgnoreCase(field)) {
                return obj.get(k);
            }
        }
        return null;
    }

    private static String jsonStr(JsonNode obj, String field) {
        if (obj == null || obj.isNull()) return "";
        JsonNode v = getField(obj, field);
        if (v != null && !v.isNull()) return v.isTextual() ? v.textValue() : v.toString();
        return "";
    }

    private static String getOptStr(JsonNode obj, String field) {
        if (obj == null || obj.isNull()) return null;
        JsonNode v = getField(obj, field);
        if (v == null || v.isNull()) return null;
        return v.isTextual() ? v.textValue() : v.toString();
    }

    @PostMapping("/batch-analyze")
    public ResponseEntity<?> batchAnalyze() {
        try {
            return ResponseEntity.ok(aiService.batchAnalyze());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Falha na análise em lote"));
        }
    }
}
