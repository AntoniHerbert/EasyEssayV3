package com.easyessay.controller;

import com.easyessay.domain.user.entity.UserMessageEntity;
import com.easyessay.domain.user.service.MessageService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;
    private final ObjectMapper objectMapper;

    @GetMapping("/{userId}")
    public ResponseEntity<?> getUserMessages(@PathVariable String userId,
                                              @RequestParam(required = false) String unreadOnly,
                                              Authentication auth) {
        String requestingUserId = (String) auth.getPrincipal();
        return ResponseEntity.ok(messageService.getUserMessages(userId, requestingUserId, "true".equals(unreadOnly)));
    }

    @PostMapping
    public ResponseEntity<?> sendMessage(@RequestBody(required = false) String rawBody, Authentication auth) {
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
                    "error", "json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler.CreateMessageRequest"));
        }

        String toUserId = node.isObject() ? jsonStr(node, "toUserId") : "";
        String message = node.isObject() ? jsonStr(node, "message") : "";
        String type = node.isObject() ? jsonStr(node, "type") : "";
        JsonNode relNode = node.isObject() ? node.get("relatedEssayId") : null;
        if (relNode == null && node.isObject()) {
            for (Iterator<String> it = node.fieldNames(); it.hasNext(); ) {
                String k = it.next();
                if (k.equalsIgnoreCase("relatedEssayId")) { relNode = node.get(k); break; }
            }
        }
        String relatedEssayId = (relNode == null || relNode.isNull()) ? null : (relNode.isTextual() ? relNode.textValue() : relNode.toString());

        List<Map<String, String>> errors = new ArrayList<>();
        if (toUserId.isEmpty()) {
            errors.add(Map.of("field", "ToUserID", "message", "Este campo é obrigatório"));
        }
        if (message.isEmpty()) {
            errors.add(Map.of("field", "Message", "message", "Este campo é obrigatório"));
        }
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Validation Error", "errors", errors));
        }

        String fromUserId = (String) auth.getPrincipal();
        UserMessageEntity msg = messageService.sendMessage(fromUserId, toUserId, message, type, relatedEssayId);
        return ResponseEntity.status(HttpStatus.CREATED).body(msg);
    }

    @PatchMapping("/{messageId}/read")
    public ResponseEntity<?> markAsRead(@PathVariable String messageId, Authentication auth) {
        String userId = (String) auth.getPrincipal();
        return ResponseEntity.ok(messageService.markAsRead(messageId, userId));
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
