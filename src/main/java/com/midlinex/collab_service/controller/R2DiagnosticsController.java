package com.midlinex.collab_service.controller;

import java.util.HashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.midlinex.collab_service.config.CloudflareR2Config;

import io.minio.BucketExistsArgs;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.Result;
import io.minio.messages.Item;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * R2 Diagnostics Controller
 * Test R2 connectivity and configuration
 */
@RestController
@RequestMapping("/api/r2/diagnostics")
@RequiredArgsConstructor
@Slf4j
public class R2DiagnosticsController {

    private final MinioClient minioClient;
    private final CloudflareR2Config r2Config;

    @GetMapping("/test-connection")
    public Map<String, Object> testConnection() {
        Map<String, Object> result = new HashMap<>();
        
        try {
            log.info("Testing R2 connection...");
            
            // Configuration info
            result.put("endpoint", r2Config.getEndpoint());
            result.put("bucketName", r2Config.getBucketName());
            result.put("region", r2Config.getRegion());
            result.put("publicUrl", r2Config.getPublicUrl());
            result.put("accessKey", r2Config.getAccessKey().substring(0, 8) + "...");
            
            // Test bucket exists
            boolean bucketExists = minioClient.bucketExists(
                BucketExistsArgs.builder()
                    .bucket(r2Config.getBucketName())
                    .build()
            );
            
            result.put("bucketExists", bucketExists);
            
            if (bucketExists) {
                // List objects in bucket
                int objectCount = 0;
                Iterable<Result<Item>> results = minioClient.listObjects(
                    ListObjectsArgs.builder()
                        .bucket(r2Config.getBucketName())
                        .maxKeys(10)
                        .build()
                );
                
                for (Result<Item> itemResult : results) {
                    objectCount++;
                }
                
                result.put("objectCount", objectCount);
                result.put("status", "SUCCESS");
                result.put("message", "R2 connection successful!");
            } else {
                result.put("status", "BUCKET_NOT_FOUND");
                result.put("message", "Bucket '" + r2Config.getBucketName() + "' does not exist");
            }
            
        } catch (Exception e) {
            log.error("R2 connection test failed", e);
            result.put("status", "ERROR");
            result.put("message", e.getMessage());
            result.put("errorType", e.getClass().getSimpleName());
            result.put("errorDetails", e.toString());
        }
        
        return result;
    }
    
    @GetMapping("/config")
    public Map<String, Object> getConfig() {
        Map<String, Object> config = new HashMap<>();
        config.put("endpoint", r2Config.getEndpoint());
        config.put("bucketName", r2Config.getBucketName());
        config.put("region", r2Config.getRegion());
        config.put("publicUrl", r2Config.getPublicUrl());
        config.put("accessKey", r2Config.getAccessKey() != null ? 
            r2Config.getAccessKey().substring(0, 8) + "..." : "NOT SET");
        config.put("secretKeySet", r2Config.getSecretKey() != null && !r2Config.getSecretKey().isEmpty());
        return config;
    }
}
