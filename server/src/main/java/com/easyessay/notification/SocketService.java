package com.easyessay.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Component
public class SocketService extends TextWebSocketHandler {

    private final Map<String, List<WebSocketSession>> clients = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule())
            .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String userId = extractUserId(session);
        if (userId == null) {
            log.warn("[Socket] Connection without userId, closing.");
            try { session.close(); } catch (Exception ignored) {}
            return;
        }
        clients.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>()).add(session);
        log.info("[Socket] Utilizador {} conectou-se.", userId);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String userId = extractUserId(session);
        if (userId != null) {
            List<WebSocketSession> sessions = clients.get(userId);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    clients.remove(userId);
                }
            }
            log.info("[Socket] Utilizador {} desconectou-se.", userId);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
    }

    public void emit(String userId, String event, Object payload) {
        List<WebSocketSession> sessions = clients.get(userId);
        if (sessions == null || sessions.isEmpty()) return;

        try {
            Map<String, Object> envelope = Map.of("event", event, "payload", payload);
            String json = objectMapper.writeValueAsString(envelope);
            TextMessage msg = new TextMessage(json);

            for (WebSocketSession session : sessions) {
                if (session.isOpen()) {
                    try {
                        synchronized (session) {
                            session.sendMessage(msg);
                        }
                    } catch (Exception e) {
                        log.error("[Socket] Falha ao enviar para cliente de {}: {}", userId, e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            log.error("[Socket] Falha ao serializar evento: {}", e.getMessage());
        }
    }

    public void notifyNewMessage(String toUserId, Object message) {
        emit(toUserId, "new_message", message);
    }

    public void notifyFriendRequest(String addresseeId, String requesterName) {
        emit(addresseeId, "friend_request", Map.of("message", requesterName + " sent you a friend request!"));
    }

    public void notifyFriendRequestAccepted(String requesterId, String accepterName) {
        emit(requesterId, "friend_request_accepted", Map.of(
                "message", accepterName + " accepted your friend request!",
                "accepterName", accepterName
        ));
    }

    private String extractUserId(WebSocketSession session) {
        try {
            if (session.getUri() != null) {
                var params = UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams();
                return params.getFirst("userId");
            }
        } catch (Exception ignored) {}
        return null;
    }
}
