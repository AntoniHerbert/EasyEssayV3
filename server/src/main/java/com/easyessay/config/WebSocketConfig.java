package com.easyessay.config;

import com.easyessay.notification.SocketService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final SocketService socketService;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(socketService, "/ws")
                .setAllowedOrigins("*")
                .addInterceptors(new org.springframework.web.socket.server.HandshakeInterceptor() {
                    @Override
                    public boolean beforeHandshake(org.springframework.http.server.ServerHttpRequest request,
                                                   org.springframework.http.server.ServerHttpResponse response,
                                                   org.springframework.web.socket.WebSocketHandler wsHandler,
                                                   java.util.Map<String, Object> attributes) {
                        String userId = org.springframework.web.util.UriComponentsBuilder.fromUri(request.getURI())
                                .build().getQueryParams().getFirst("userId");
                        if (userId == null || userId.isEmpty()) {
                            response.setStatusCode(org.springframework.http.HttpStatus.BAD_REQUEST);
                            response.getHeaders().setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
                            try {
                                response.getBody().write("{\"error\":\"userId is required\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                            } catch (java.io.IOException ignored) {
                            }
                            return false;
                        }
                        return true;
                    }

                    @Override
                    public void afterHandshake(org.springframework.http.server.ServerHttpRequest request,
                                               org.springframework.http.server.ServerHttpResponse response,
                                               org.springframework.web.socket.WebSocketHandler wsHandler, Exception exception) {
                    }
                });
    }
}
