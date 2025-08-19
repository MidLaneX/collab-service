package com.midlinex.collab_service.config;
import java.util.UUID;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketEventListener {

    @EventListener
    public void handleWebSocketConnectListener(SessionConnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        
        // Get user ID from connection headers
        String userIdFromHeader = headerAccessor.getFirstNativeHeader("userID");
        
        log.info("Received a new WebSocket connection. Session ID: {}, User ID from header: {}", sessionId, userIdFromHeader);
        
        String finalUserId = determineUserId(userIdFromHeader, sessionId);
        
        // Store user info in session attributes
        var sessionAttributes = headerAccessor.getSessionAttributes();
        if (sessionAttributes != null) {
            sessionAttributes.put("userId", finalUserId);
            sessionAttributes.put("originalUserId", userIdFromHeader);
            log.info("Stored user ID in session: {} (original: {})", finalUserId, userIdFromHeader);
            
            // CRITICAL: Set the user principal for Spring Security user destination mapping
            headerAccessor.setUser(() -> finalUserId);
            log.info("Set user principal for session {}: {}", sessionId, finalUserId);
        }
    }
    
    private String determineUserId(String userIdFromHeader, String sessionId) {
        if (userIdFromHeader != null && !userIdFromHeader.trim().isEmpty()) {
            try {
                // Try to parse as UUID first to validate format
                UUID.fromString(userIdFromHeader.trim());
                log.info("Using user ID as provided: {}", userIdFromHeader.trim());
                return userIdFromHeader.trim();
            } catch (IllegalArgumentException e) {
                // If not a valid UUID, treat as string and convert
                UUID convertedUuid = UUID.nameUUIDFromBytes(userIdFromHeader.trim().getBytes());
                String convertedId = convertedUuid.toString();
                log.info("Converted user ID string '{}' to UUID: {}", userIdFromHeader, convertedId);
                return convertedId;
            }
        } else {
            // Fallback to session-based UUID
            UUID sessionUuid = sessionId != null ? UUID.nameUUIDFromBytes(sessionId.getBytes()) : UUID.randomUUID();
            String sessionBasedId = sessionUuid.toString();
            log.warn("No user ID in header, using session-based UUID: {}", sessionBasedId);
            return sessionBasedId;
        }
    }

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        
        String username = null;
        String userId = null;
        
        var sessionAttributes = headerAccessor.getSessionAttributes();
        if (sessionAttributes != null) {
            username = (String) sessionAttributes.get("username");
            Object userIdObj = sessionAttributes.get("userId");
            if (userIdObj instanceof String userIdStr) {
                userId = userIdStr;
            }
        }
        
        if (username != null) {
            log.info("User {} disconnected. Session ID: {}", username, headerAccessor.getSessionId());
        } else if (userId != null) {
            log.info("User {} disconnected. Session ID: {}", userId, headerAccessor.getSessionId());
        } else {
            log.info("Anonymous user disconnected. Session ID: {}", headerAccessor.getSessionId());
        }
    }
}
