package com.easyessay.controller;

import com.easyessay.domain.user.entity.UserEntity;
import com.easyessay.domain.user.service.AuthService;
import com.easyessay.exception.AppException;
import com.easyessay.security.JwtUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    @PostMapping("/signup")
    public ResponseEntity<?> register(@RequestBody(required = false) String rawBody, HttpServletResponse response) {
        Map<String, String> req;
        try {
            req = bindStrings(rawBody, "RegisterRequest", List.of("username", "password", "displayName", "bio"));
        } catch (BindError e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Dados inválidos: " + e.getMessage()));
        }
        String username = req.get("username");
        String password = req.get("password");
        String displayName = req.get("displayName");
        String bio = req.get("bio");

        List<String> errs = new ArrayList<>();
        int userLen = username.codePointCount(0, username.length());
        if (username.isEmpty()) errs.add(fieldErr("RegisterRequest", "Username", "required"));
        else if (userLen < 3) errs.add(fieldErr("RegisterRequest", "Username", "min"));
        else if (userLen > 30) errs.add(fieldErr("RegisterRequest", "Username", "max"));
        if (password.isEmpty()) errs.add(fieldErr("RegisterRequest", "Password", "required"));
        else if (password.codePointCount(0, password.length()) < 6) errs.add(fieldErr("RegisterRequest", "Password", "min"));
        if (displayName.isEmpty()) errs.add(fieldErr("RegisterRequest", "DisplayName", "required"));
        if (!errs.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Dados inválidos: " + String.join("\n", errs)));
        }

        UserEntity user;
        try {
            user = authService.register(username, password, displayName, bio);
        } catch (AppException e) {
            if (e.getStatus() == HttpStatus.CONFLICT) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Nome de usuário já está em uso."));
            }
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Falha ao registrar."));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Falha ao registrar."));
        }
        jwtUtil.setSessionCookie(response, user.getId());

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", user.getId(), "username", user.getUsername()));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody(required = false) String rawBody, HttpServletResponse response) {
        Map<String, String> req;
        try {
            req = bindStrings(rawBody, "LoginRequest", List.of("username", "password"));
        } catch (BindError e) {
            req = null;
        }
        if (req == null || req.get("username").isEmpty() || req.get("password").isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Nome de usuário e senha são obrigatórios."));
        }
        UserEntity user;
        try {
            user = authService.login(req.get("username"), req.get("password"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Credenciais inválidas."));
        }
        jwtUtil.setSessionCookie(response, user.getId());
        return ResponseEntity.ok(Map.of("id", user.getId(), "username", user.getUsername()));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletResponse response) {
        jwtUtil.clearSessionCookie(response);
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication authentication, HttpServletResponse response) {
        if (authentication == null) return ResponseEntity.status(401).body(Map.of("error", "Not authenticated"));
        String userId = (String) authentication.getPrincipal();
        try {
            return ResponseEntity.ok(authService.getCurrentUser(userId));
        } catch (Exception e) {
            jwtUtil.clearSessionCookie(response);
            return ResponseEntity.status(404).body(Map.of("error", "User not found"));
        }
    }

    private static final class BindError extends Exception {
        BindError(String msg) { super(msg); }
    }

    private static String fieldErr(String struct, String field, String tag) {
        return "Key: '" + struct + "." + field + "' Error:Field validation for '" + field + "' failed on the '" + tag + "' tag";
    }

    private Map<String, String> bindStrings(String rawBody, String goStruct, List<String> fields) throws BindError {
        if (rawBody == null || rawBody.isBlank()) throw new BindError("EOF");
        JsonNode node;
        try {
            node = objectMapper.readTree(rawBody);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new BindError(String.valueOf(e.getOriginalMessage()));
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (String f : fields) out.put(f, "");
        if (node == null || node.isMissingNode()) throw new BindError("EOF");
        if (node.isNull()) return out;
        if (!node.isObject()) {
            throw new BindError("json: cannot unmarshal " + goJsonType(node) + " into Go value of type handler." + goStruct);
        }
        String firstTypeError = null;
        Set<String> exactKeys = new HashSet<>();
        node.fieldNames().forEachRemaining(exactKeys::add);
        for (Iterator<Map.Entry<String, JsonNode>> it = node.fields(); it.hasNext(); ) {
            Map.Entry<String, JsonNode> e = it.next();
            String target = null;
            for (String f : fields) {
                if (f.equals(e.getKey())) { target = f; break; }
            }
            if (target == null) {
                for (String f : fields) {
                    if (f.equalsIgnoreCase(e.getKey()) && !exactKeys.contains(f)) { target = f; break; }
                }
            }
            if (target == null) continue;
            JsonNode v = e.getValue();
            if (v.isNull()) continue;
            if (!v.isTextual()) {
                if (firstTypeError == null) {
                    firstTypeError = "json: cannot unmarshal " + goJsonType(v) + " into Go struct field "
                            + goStruct + "." + e.getKey() + " of type string";
                }
                continue;
            }
            out.put(target, v.textValue());
        }
        if (firstTypeError != null) throw new BindError(firstTypeError);
        return out;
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
