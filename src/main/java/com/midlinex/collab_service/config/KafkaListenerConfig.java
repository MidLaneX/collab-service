package com.midlinex.collab_service.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;

@Configuration
@EnableKafka
public class KafkaListenerConfig {
    // Configuration is handled by Spring Boot auto-configuration
    // with properties in application.yml
}