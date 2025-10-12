package com.midlinex.collab_service.config;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@EntityScan(basePackages = "com.midlinex.collab_service.model")
@EnableJpaRepositories(basePackages = "com.midlinex.collab_service.repository")
public class TestJpaConfig {
}