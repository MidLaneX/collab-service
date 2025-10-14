package com.midlinex.collab_service.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Enable simple broker for destinations starting with /topic (for public/group messages)
        // and /queue (for private messages)
        config.enableSimpleBroker("/topic", "/queue");
        
        // Set application destination prefix for client messages
        config.setApplicationDestinationPrefixes("/app");
        
        // Set user destination prefix for private messages
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Register STOMP endpoint with SockJS fallback
        // Allow all origins to pass Spring's CORS validation
        // CORS headers will be removed by CorsHeaderRemovalFilter since API Gateway handles CORS
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*") // Allow all origins to pass Spring's CORS validation
                .withSockJS()
                .setHeartbeatTime(25000) // Set heartbeat to 25 seconds
                .setDisconnectDelay(5000); // Set disconnect delay to 5 seconds
        
        // Also register without SockJS for native WebSocket support
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*"); // Allow all origins to pass Spring's CORS validation
    }
}
