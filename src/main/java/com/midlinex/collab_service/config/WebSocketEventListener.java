package com.midlinex.collab_service.config;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import com.midlinex.collab_service.kafka.KafkaProducerService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketEventListener {

    private final KafkaProducerService kafkaProducerService;

    @EventListener
    public void handleWebSocketConnectListener(SessionConnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        
        log.info("Received a new WebSocket connection. Session ID: {}", sessionId);
        
        // You can add authentication logic here
        // For now, we'll use session ID as user identifier
        UUID userId = sessionId != null ? UUID.nameUUIDFromBytes(sessionId.getBytes()) : UUID.randomUUID();
        
        // Store user info in session attributes
        if (headerAccessor.getSessionAttributes() != null) {
            headerAccessor.getSessionAttributes().put("userId", userId);
        }
    }

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        
        String username = null;
        UUID userId = null;
        
        if (headerAccessor.getSessionAttributes() != null) {
            username = (String) headerAccessor.getSessionAttributes().get("username");
            userId = (UUID) headerAccessor.getSessionAttributes().get("userId");
        }
        
        if (username != null) {
            log.info("User {} disconnected. Session ID: {}", username, headerAccessor.getSessionId());
            
            // Send user offline status to Kafka for broadcasting
            if (userId != null) {
                kafkaProducerService.sendUserStatus(userId, "offline");
            }
        } else {
            log.info("Anonymous user disconnected. Session ID: {}", headerAccessor.getSessionId());
        }
    }
}
