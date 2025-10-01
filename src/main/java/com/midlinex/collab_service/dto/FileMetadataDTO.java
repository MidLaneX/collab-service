package com.midlinex.collab_service.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileMetadataDTO {
    private UUID id;
    private String originalFilename;
    private String storedFilename;
    private Long fileSize;
    private String contentType;
    private String fileUrl;
    private String bucketName;
    private String objectKey;
    private UUID uploadedById;
    private String uploadedByUsername;
    private Boolean isEncrypted;
    private Instant createdAt;
    private Instant expiresAt;
}