package com.midlinex.collab_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Web Configuration for Collab Service
 * 
 * IMPORTANT: CORS is handled by API Gateway
 * This service should NOT add any CORS headers to avoid conflicts
 */
@Configuration
public class WebConfig {
    
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        // Return null to disable CORS processing at this service level
        // API Gateway will handle all CORS
        return request -> null;
    }
}
