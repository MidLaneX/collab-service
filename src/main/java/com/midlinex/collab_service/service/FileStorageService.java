package com.midlinex.collab_service.service;

import com.midlinex.collab_service.config.CloudflareR2Config;
import com.midlinex.collab_service.model.FileMetadatum;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.FileMetadataRepository;
import com.midlinex.collab_service.repository.UserRepository;
import io.minio.*;
import io.minio.errors.*;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileStorageService {

    private final MinioClient minioClient;
    private final CloudflareR2Config r2Config;
    private final FileMetadataRepository fileMetadataRepository;
    private final UserRepository userRepository;

    @Value("${cloudflare.r2.public-url:}")
    private String r2PublicUrl;

    /**
     * Upload file to Cloudflare R2
     */
    public FileMetadatum uploadFile(MultipartFile file, UUID userId) throws IOException {
        try {
            log.info("Starting file upload to R2 for user: {}", userId);

            // Validate file
            if (file.isEmpty()) {
                throw new IllegalArgumentException("File is empty");
            }

            // Get user
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));

            // Generate unique filename
            String originalFilename = file.getOriginalFilename();
            String storedFilename = generateUniqueFilename(originalFilename);
            String objectKey = "uploads/" + userId + "/" + storedFilename;

            log.info("Uploading file: {} as {} to bucket: {}", originalFilename, objectKey, r2Config.getBucketName());

            // Ensure bucket exists
            ensureBucketExists();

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

            log.info("File uploaded successfully to R2: {}", objectKey);

            // Generate file URL
            String fileUrl = generateFileUrl(objectKey);
            log.info("Generated file URL: {}", fileUrl);

            // Save metadata to database
            FileMetadatum fileMetadata = new FileMetadatum();
            fileMetadata.setOriginalFilename(originalFilename);
            fileMetadata.setStoredFilename(storedFilename);
            fileMetadata.setFileSize(file.getSize());
            fileMetadata.setContentType(file.getContentType());
            fileMetadata.setFileUrl(fileUrl);
            fileMetadata.setBucketName(r2Config.getBucketName());
            fileMetadata.setObjectKey(objectKey);
            fileMetadata.setUploadedBy(user);
            fileMetadata.setIsEncrypted(false);
            fileMetadata.setCreatedAt(Instant.now());

            FileMetadatum savedMetadata = fileMetadataRepository.save(fileMetadata);
            log.info("File metadata saved to database: {}", savedMetadata.getId());

            return savedMetadata;

        } catch (MinioException | InvalidKeyException | NoSuchAlgorithmException e) {
            log.error("Error uploading file to R2", e);
            throw new IOException("Failed to upload file to R2: " + e.getMessage(), e);
        }
    }

    /**
     * Download file from Cloudflare R2
     */
    public InputStream downloadFile(UUID fileId) throws IOException {
        try {
            FileMetadatum fileMetadata = fileMetadataRepository.findById(fileId)
                    .orElseThrow(() -> new IllegalArgumentException("File not found: " + fileId));

            log.info("Downloading file from R2: {}", fileMetadata.getObjectKey());

            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(fileMetadata.getBucketName())
                            .object(fileMetadata.getObjectKey())
                            .build()
            );

        } catch (MinioException | InvalidKeyException | NoSuchAlgorithmException e) {
            log.error("Error downloading file from R2", e);
            throw new IOException("Failed to download file from R2: " + e.getMessage(), e);
        }
    }

    /**
     * Delete file from Cloudflare R2
     */
    public void deleteFile(UUID fileId) throws IOException {
        try {
            FileMetadatum fileMetadata = fileMetadataRepository.findById(fileId)
                    .orElseThrow(() -> new IllegalArgumentException("File not found: " + fileId));

            log.info("Deleting file from R2: {}", fileMetadata.getObjectKey());

            // Delete from R2
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(fileMetadata.getBucketName())
                            .object(fileMetadata.getObjectKey())
                            .build()
            );

            // Delete metadata from database
            fileMetadataRepository.delete(fileMetadata);

            log.info("File deleted successfully: {}", fileId);

        } catch (MinioException | InvalidKeyException | NoSuchAlgorithmException e) {
            log.error("Error deleting file from R2", e);
            throw new IOException("Failed to delete file from R2: " + e.getMessage(), e);
        }
    }

    /**
     * Get file metadata
     */
    public FileMetadatum getFileMetadata(UUID fileId) {
        return fileMetadataRepository.findById(fileId)
                .orElseThrow(() -> new IllegalArgumentException("File not found: " + fileId));
    }

    /**
     * Get all files uploaded by a user
     */
    public List<FileMetadatum> getUserFiles(UUID userId) {
        return fileMetadataRepository.findByUploadedById(userId);
    }

    /**
     * Generate presigned URL for secure file access
     */
    public String generatePresignedUrl(UUID fileId, int expiryMinutes) throws IOException {
        try {
            FileMetadatum fileMetadata = fileMetadataRepository.findById(fileId)
                    .orElseThrow(() -> new IllegalArgumentException("File not found: " + fileId));

            log.info("Generating presigned URL for file: {}", fileMetadata.getObjectKey());

            String presignedUrl = minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(fileMetadata.getBucketName())
                            .object(fileMetadata.getObjectKey())
                            .expiry(expiryMinutes, TimeUnit.MINUTES)
                            .build()
            );

            log.info("Generated presigned URL: {}", presignedUrl);
            return presignedUrl;

        } catch (MinioException | InvalidKeyException | NoSuchAlgorithmException e) {
            log.error("Error generating presigned URL", e);
            throw new IOException("Failed to generate presigned URL: " + e.getMessage(), e);
        }
    }

    /**
     * Ensure bucket exists, create if not
     */
    private void ensureBucketExists() throws MinioException, IOException, InvalidKeyException, NoSuchAlgorithmException {
        boolean exists = minioClient.bucketExists(
                BucketExistsArgs.builder()
                        .bucket(r2Config.getBucketName())
                        .build()
        );

        if (!exists) {
            log.info("Creating bucket: {}", r2Config.getBucketName());
            minioClient.makeBucket(
                    MakeBucketArgs.builder()
                            .bucket(r2Config.getBucketName())
                            .build()
            );
            log.info("Bucket created: {}", r2Config.getBucketName());
        }
    }

    /**
     * Generate unique filename
     */
    private String generateUniqueFilename(String originalFilename) {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        String extension = "";

        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        }

        return timestamp + "_" + uuid + extension;
    }

    /**
     * Generate file URL using public development URL or custom domain
     */
    private String generateFileUrl(String objectKey) {
        // If R2 public URL is configured, use it
        if (r2PublicUrl != null && !r2PublicUrl.isEmpty()) {
            // Remove trailing slash if present
            String baseUrl = r2PublicUrl.endsWith("/") ? r2PublicUrl.substring(0, r2PublicUrl.length() - 1) : r2PublicUrl;
            return baseUrl + "/" + objectKey;
        }

        // Fallback: use presigned URL approach (will need to be regenerated periodically)
        log.warn("R2 public URL not configured. File URLs will need presigned URL generation.");
        return objectKey; // Will need to generate presigned URL when accessing
    }

    /**
     * Link file to a message (private or group)
     */
    @Transactional
    public FileMetadatum linkFileToMessage(UUID fileId, UUID messageId, String messageType) {
        FileMetadatum fileMetadata = fileMetadataRepository.findById(fileId)
                .orElseThrow(() -> new IllegalArgumentException("File not found: " + fileId));

        log.info("Linking file {} to {} message {}", fileId, messageType, messageId);

        // Link based on message type
        if ("PRIVATE".equalsIgnoreCase(messageType)) {
            fileMetadata.setPrivateMessage(
                    new com.midlinex.collab_service.model.PrivateChatMessage() {{
                        setId(messageId);
                    }}
            );
        } else if ("GROUP".equalsIgnoreCase(messageType)) {
            fileMetadata.setGroupMessage(
                    new com.midlinex.collab_service.model.GroupChatMessage() {{
                        setId(messageId);
                    }}
            );
        } else {
            throw new IllegalArgumentException("Invalid message type: " + messageType);
        }

        return fileMetadataRepository.save(fileMetadata);
    }
}
