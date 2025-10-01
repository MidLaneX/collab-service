package com.midlinex.collab_service.service;

import com.midlinex.collab_service.config.CloudflareR2Config;
import com.midlinex.collab_service.dto.FileMetadataDTO;
import com.midlinex.collab_service.dto.FileUploadResponse;
import com.midlinex.collab_service.model.FileMetadatum;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.FileMetadataRepository;
import com.midlinex.collab_service.repository.UserRepository;
import io.minio.GetObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileService {

    private final FileMetadataRepository fileMetadataRepository;
    private final UserRepository userRepository;
    private final MinioClient minioClient;
    private final CloudflareR2Config r2Config;

    @Value("${file.upload.max-size:52428800}") // 50MB default
    private long maxFileSize;

    @Value("${file.upload.allowed-types}")
    private String allowedTypes;

    /**
     * Upload file to Cloudflare R2 and save metadata
     */
    @Transactional
    public FileUploadResponse uploadFile(MultipartFile file, UUID userId) {
        try {
            // Validate file
            ValidationResult validation = validateFile(file);
            if (!validation.isValid()) {
                return FileUploadResponse.error(validation.getError());
            }

            // Get user
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new IllegalArgumentException("User not found"));

            // Generate secure filename
            String storedFilename = generateSecureFilename(file.getOriginalFilename(), userId);
            String objectKey = "files/" + storedFilename;

            // Upload to R2
            try (InputStream inputStream = file.getInputStream()) {
                minioClient.putObject(
                        PutObjectArgs.builder()
                                .bucket(r2Config.getBucketName())
                                .object(objectKey)
                                .stream(inputStream, file.getSize(), -1)
                                .contentType(file.getContentType())
                                .build()
                );
            }

            // Generate file URL using public domain if available
            String fileUrl;
            if (r2Config.getPublicUrl() != null && !r2Config.getPublicUrl().isEmpty()) {
                // Use public URL for file access
                fileUrl = String.format("%s/%s", r2Config.getPublicUrl(), objectKey);
            } else {
                // Fallback to private endpoint (requires presigned URLs)
                fileUrl = String.format("https://%s/%s/%s", 
                        extractHostFromEndpoint(r2Config.getEndpoint()), 
                        r2Config.getBucketName(), 
                        objectKey);
            }

            // Save metadata
            FileMetadatum fileMetadata = new FileMetadatum();
            fileMetadata.setOriginalFilename(file.getOriginalFilename());
            fileMetadata.setStoredFilename(storedFilename);
            fileMetadata.setFileSize(file.getSize());
            fileMetadata.setContentType(file.getContentType());
            fileMetadata.setFileUrl(fileUrl);
            fileMetadata.setBucketName(r2Config.getBucketName());
            fileMetadata.setObjectKey(objectKey);
            fileMetadata.setUploadedBy(user);
            fileMetadata.setIsEncrypted(false);
            fileMetadata.setCreatedAt(Instant.now());

            FileMetadatum saved = fileMetadataRepository.save(fileMetadata);

            log.info("File uploaded successfully: {} by user {}", storedFilename, userId);
            return FileUploadResponse.success(convertToDTO(saved));

        } catch (Exception e) {
            log.error("Failed to upload file: {}", e.getMessage(), e);
            return FileUploadResponse.error("Failed to upload file: " + e.getMessage());
        }
    }

    /**
     * Download file from R2
     */
    public InputStream downloadFile(UUID fileId, UUID userId) throws Exception {
        // Verify access
        if (!hasUserAccessToFile(fileId, userId)) {
            throw new SecurityException("Access denied to file");
        }

        FileMetadatum fileMetadata = fileMetadataRepository.findById(fileId)
                .orElseThrow(() -> new IllegalArgumentException("File not found"));

        return minioClient.getObject(
                GetObjectArgs.builder()
                        .bucket(fileMetadata.getBucketName())
                        .object(fileMetadata.getObjectKey())
                        .build()
        );
    }

    /**
     * Generate presigned URL for file download
     */
    public String generateDownloadUrl(UUID fileId, UUID userId, int expirySeconds) throws Exception {
        // Verify access
        if (!hasUserAccessToFile(fileId, userId)) {
            throw new SecurityException("Access denied to file");
        }

        FileMetadatum fileMetadata = fileMetadataRepository.findById(fileId)
                .orElseThrow(() -> new IllegalArgumentException("File not found"));

        return minioClient.getPresignedObjectUrl(
                GetPresignedObjectUrlArgs.builder()
                        .method(Method.GET)
                        .bucket(fileMetadata.getBucketName())
                        .object(fileMetadata.getObjectKey())
                        .expiry(expirySeconds)
                        .build()
        );
    }

    /**
     * Get file metadata by ID
     */
    public Optional<FileMetadataDTO> getFileMetadata(UUID fileId, UUID userId) {
        if (!hasUserAccessToFile(fileId, userId)) {
            return Optional.empty();
        }

        return fileMetadataRepository.findById(fileId)
                .map(this::convertToDTO);
    }

    /**
     * Get file metadata by ID for WebSocket context (simpler access check)
     * Used during message sending when file hasn't been linked to messages yet
     */
    @Transactional(readOnly = true)
    public Optional<FileMetadataDTO> getFileMetadataForMessage(UUID fileId, UUID uploaderId) {
        // For message sending, just check if user uploaded the file
        return fileMetadataRepository.findByIdAndUploadedBy_Id(fileId, uploaderId)
                .map(this::convertToDTO);
    }

    /**
     * Get files uploaded by user
     */
    public Page<FileMetadataDTO> getUserFiles(UUID userId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return fileMetadataRepository.findByUploadedByIdOrderByCreatedAtDesc(userId, pageable)
                .map(this::convertToDTO);
    }

    /**
     * Get files accessible by user (owned or shared)
     */
    public Page<FileMetadataDTO> getAccessibleFiles(UUID userId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return fileMetadataRepository.findFilesAccessibleByUser(userId, pageable)
                .map(this::convertToDTO);
    }

    /**
     * Delete file
     */
    @Transactional
    public boolean deleteFile(UUID fileId, UUID userId) {
        try {
            Optional<FileMetadatum> fileOpt = fileMetadataRepository.findById(fileId);
            if (fileOpt.isEmpty()) {
                return false;
            }

            FileMetadatum file = fileOpt.get();
            
            // Only allow owner to delete file
            if (!file.getUploadedBy().getId().equals(userId)) {
                throw new SecurityException("Only file owner can delete file");
            }

            // Delete from R2
            minioClient.removeObject(
                    io.minio.RemoveObjectArgs.builder()
                            .bucket(file.getBucketName())
                            .object(file.getObjectKey())
                            .build()
            );

            // Delete metadata
            fileMetadataRepository.deleteById(fileId);

            log.info("File deleted successfully: {} by user {}", file.getStoredFilename(), userId);
            return true;

        } catch (Exception e) {
            log.error("Failed to delete file {}: {}", fileId, e.getMessage(), e);
            return false;
        }
    }

    /**
     * Check if user has access to file
     */
    /**
     * Check if user has access to file (more robust check)
     */
    public boolean hasUserAccessToFile(UUID fileId, UUID userId) {
        try {
            // First check if user is the uploader
            if (fileMetadataRepository.isFileUploadedByUser(fileId, userId)) {
                return true;
            }
            
            // Then check access via private messages
            if (fileMetadataRepository.hasAccessViaPrivateMessage(fileId, userId)) {
                return true;
            }
            
            // Finally check access via group messages
            return fileMetadataRepository.hasAccessViaGroupMessage(fileId, userId);
            
        } catch (Exception e) {
            log.warn("Error checking file access for fileId {} and userId {}: {}", fileId, userId, e.getMessage());
            // Fallback to original method
            try {
                return fileMetadataRepository.hasUserAccessToFile(fileId, userId);
            } catch (Exception fallbackException) {
                log.error("Fallback access check also failed: {}", fallbackException.getMessage());
                return false;
            }
        }
    }

    /**
     * Get user's file storage statistics
     */
    public FileStorageStats getUserStorageStats(UUID userId) {
        long fileCount = fileMetadataRepository.countByUploadedById(userId);
        long totalSize = fileMetadataRepository.getTotalFileSizeByUserId(userId);
        
        return FileStorageStats.builder()
                .fileCount(fileCount)
                .totalSizeBytes(totalSize)
                .totalSizeMB(totalSize / (1024 * 1024))
                .build();
    }

    /**
     * Validate uploaded file
     */
    private ValidationResult validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return ValidationResult.error("File is empty");
        }

        if (file.getSize() > maxFileSize) {
            return ValidationResult.error("File size exceeds maximum allowed size of " + (maxFileSize / 1024 / 1024) + "MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !isContentTypeAllowed(contentType)) {
            return ValidationResult.error("File type not allowed. Allowed types: " + allowedTypes);
        }

        return ValidationResult.valid();
    }

    /**
     * Check if content type is allowed
     */
    private boolean isContentTypeAllowed(String contentType) {
        if (allowedTypes == null) {
            return true;
        }
        
        List<String> allowed = Arrays.asList(allowedTypes.split(","));
        return allowed.stream().anyMatch(contentType::equalsIgnoreCase);
    }

    /**
     * Generate secure filename
     */
    private String generateSecureFilename(String originalFilename, UUID userId) {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String randomId = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String extension = getFileExtension(originalFilename);
        
        return String.format("%s/%s_%s%s", 
                userId.toString(), 
                timestamp, 
                randomId, 
                extension.isEmpty() ? "" : "." + extension);
    }

    /**
     * Get file extension
     */
    private String getFileExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf(".") + 1);
    }

    /**
     * Extract host from endpoint URL
     */
    private String extractHostFromEndpoint(String endpoint) {
        try {
            return endpoint.replace("https://", "").replace("http://", "");
        } catch (Exception e) {
            return endpoint;
        }
    }

    /**
     * Convert FileMetadatum to DTO
     */
    private FileMetadataDTO convertToDTO(FileMetadatum file) {
        return FileMetadataDTO.builder()
                .id(file.getId())
                .originalFilename(file.getOriginalFilename())
                .storedFilename(file.getStoredFilename())
                .fileSize(file.getFileSize())
                .contentType(file.getContentType())
                .fileUrl(file.getFileUrl())
                .bucketName(file.getBucketName())
                .objectKey(file.getObjectKey())
                .uploadedById(file.getUploadedBy().getId())
                .uploadedByUsername(file.getUploadedBy().getUsername())
                .isEncrypted(file.getIsEncrypted())
                .createdAt(file.getCreatedAt())
                .expiresAt(file.getExpiresAt())
                .build();
    }

    /**
     * Validation result helper class
     */
    @lombok.Data
    @lombok.AllArgsConstructor
    private static class ValidationResult {
        private boolean valid;
        private String error;

        public static ValidationResult valid() {
            return new ValidationResult(true, null);
        }

        public static ValidationResult error(String error) {
            return new ValidationResult(false, error);
        }
    }

    /**
     * Test R2 connection and configuration
     */
    public org.springframework.http.ResponseEntity<java.util.Map<String, Object>> testR2Connection() {
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        
        try {
            // Test configuration values
            result.put("endpoint", r2Config.getEndpoint());
            result.put("bucketName", r2Config.getBucketName());
            result.put("region", r2Config.getRegion());
            result.put("accessKeySet", r2Config.getAccessKey() != null && !r2Config.getAccessKey().isEmpty());
            result.put("secretKeySet", r2Config.getSecretKey() != null && !r2Config.getSecretKey().isEmpty());
            
            // Test MinIO client
            try {
                // Try to check if bucket exists
                boolean bucketExists = minioClient.bucketExists(
                    io.minio.BucketExistsArgs.builder()
                        .bucket(r2Config.getBucketName())
                        .build()
                );
                result.put("bucketExists", bucketExists);
                result.put("connectionStatus", "SUCCESS");
                
                log.info("R2 connection test successful. Bucket exists: {}", bucketExists);
                
            } catch (Exception e) {
                log.error("R2 connection test failed: {}", e.getMessage(), e);
                result.put("connectionStatus", "FAILED");
                result.put("connectionError", e.getMessage());
                
                // Check specific error types
                if (e.getMessage().contains("403")) {
                    result.put("errorType", "AUTHENTICATION_ERROR");
                } else if (e.getMessage().contains("404")) {
                    result.put("errorType", "BUCKET_NOT_FOUND");
                } else if (e.getMessage().contains("connection")) {
                    result.put("errorType", "NETWORK_ERROR");
                } else {
                    result.put("errorType", "UNKNOWN_ERROR");
                }
            }
            
            return org.springframework.http.ResponseEntity.ok(result);
            
        } catch (Exception e) {
            log.error("R2 configuration test failed: {}", e.getMessage(), e);
            result.put("configurationStatus", "FAILED");
            result.put("configurationError", e.getMessage());
            return org.springframework.http.ResponseEntity.status(500).body(result);
        }
    }

    /**
     * File storage statistics
     */
    @lombok.Data
    @lombok.Builder
    public static class FileStorageStats {
        private long fileCount;
        private long totalSizeBytes;
        private long totalSizeMB;
    }
}