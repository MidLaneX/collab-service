package com.midlinex.collab_service.service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.midlinex.collab_service.config.CloudflareR2Config;
import com.midlinex.collab_service.model.EncryptionKey;
import com.midlinex.collab_service.model.FileMetaData;
import com.midlinex.collab_service.repository.FileMetaDataRepository;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileStorageService {

    private final MinioClient minioClient;
    private final CloudflareR2Config r2Config;
    private final FileMetaDataRepository fileMetaDataRepository;
    private final EncryptionService encryptionService;
    private final KeyManagementService keyManagementService;

    @Value("${file.upload.max-size:52428800}") // 50MB default
    private long maxFileSize;

    @Value("${file.upload.allowed-types}")
    private String allowedTypes;

    /**
     * Upload file to Cloudflare R2 with encryption
     */
    @Transactional
    public FileMetaData uploadFile(MultipartFile file, String uploadedBy, String messageId, 
                                  boolean encrypt, String chatId, String chatType) {
        try {
            // Validate file
            validateFile(file);

            // Generate unique object key
            String objectKey = generateObjectKey(file.getOriginalFilename());
            
            byte[] fileContent = file.getBytes();
            UUID encryptionKeyId = null;
            
            // Encrypt file if requested
            if (encrypt) {
                Optional<SecretKey> secretKeyOpt = getEncryptionKey(chatId, chatType, uploadedBy);
                if (secretKeyOpt.isPresent()) {
                    fileContent = encryptionService.encryptFile(fileContent, secretKeyOpt.get());
                    // Get encryption key ID for reference
                    if ("PRIVATE".equals(chatType)) {
                        String[] userIds = chatId.split(":");
                        var keyOpt = keyManagementService.getPrivateChatKey(userIds[0], userIds[1]);
                        encryptionKeyId = keyOpt.map(k -> k.getId()).orElse(null);
                    } else if ("GROUP".equals(chatType)) {
                        var keyOpt = keyManagementService.getGroupChatKey(chatId);
                        encryptionKeyId = keyOpt.map(k -> k.getId()).orElse(null);
                    }
                }
            }

            // Upload to R2
            try (InputStream inputStream = new ByteArrayInputStream(fileContent)) {
                minioClient.putObject(
                    PutObjectArgs.builder()
                        .bucket(r2Config.getBucketName())
                        .object(objectKey)
                        .stream(inputStream, fileContent.length, -1)
                        .contentType(file.getContentType())
                        .build()
                );
            }

            // Generate file URL
            String fileUrl = generateFileUrl(objectKey);

            // Save metadata
            FileMetaData metadata = FileMetaData.builder()
                    .originalFilename(file.getOriginalFilename())
                    .storedFilename(objectKey)
                    .fileSize(file.getSize())
                    .contentType(file.getContentType())
                    .fileUrl(fileUrl)
                    .bucketName(r2Config.getBucketName())
                    .objectKey(objectKey)
                    .uploadedBy(uploadedBy)
                    .messageId(messageId != null ? UUID.fromString(messageId) : null)
                    .isEncrypted(encrypt)
                    .encryptionKeyId(encryptionKeyId)
                    .build();

            return fileMetaDataRepository.save(metadata);

        } catch (Exception e) {
            log.error("Error uploading file", e);
            throw new RuntimeException("File upload failed", e);
        }
    }

    /**
     * Download file from Cloudflare R2 with decryption
     */
    public byte[] downloadFile(String fileId, String userId) {
        try {
            Optional<FileMetaData> metadataOpt = fileMetaDataRepository.findById(UUID.fromString(fileId));
            if (metadataOpt.isEmpty()) {
                throw new RuntimeException("File not found: " + fileId);
            }

            FileMetaData metadata = metadataOpt.get();

            // Download from R2
            InputStream inputStream = minioClient.getObject(
                GetObjectArgs.builder()
                    .bucket(metadata.getBucketName())
                    .object(metadata.getObjectKey())
                    .build()
            );

            byte[] fileContent = inputStream.readAllBytes();
            inputStream.close();

            // Decrypt if encrypted
            if (metadata.getIsEncrypted() && metadata.getEncryptionKeyId() != null) {
                Optional<SecretKey> secretKeyOpt = getDecryptionKey(metadata.getEncryptionKeyId(), userId);
                if (secretKeyOpt.isPresent()) {
                    fileContent = encryptionService.decryptFile(fileContent, secretKeyOpt.get());
                } else {
                    throw new RuntimeException("Decryption key not available");
                }
            }

            return fileContent;

        } catch (Exception e) {
            log.error("Error downloading file", e);
            throw new RuntimeException("File download failed", e);
        }
    }

    /**
     * Delete file from R2 and database
     */
    @Transactional
    public void deleteFile(String fileId, String userId) {
        try {
            Optional<FileMetaData> metadataOpt = fileMetaDataRepository.findById(UUID.fromString(fileId));
            if (metadataOpt.isEmpty()) {
                throw new RuntimeException("File not found: " + fileId);
            }

            FileMetaData metadata = metadataOpt.get();

            // Check authorization
            if (!metadata.getUploadedBy().equals(userId)) {
                throw new RuntimeException("Unauthorized to delete file");
            }

            // Delete from R2
            minioClient.removeObject(
                RemoveObjectArgs.builder()
                    .bucket(metadata.getBucketName())
                    .object(metadata.getObjectKey())
                    .build()
            );

            // Delete metadata
            fileMetaDataRepository.delete(metadata);

        } catch (Exception e) {
            log.error("Error deleting file", e);
            throw new RuntimeException("File deletion failed", e);
        }
    }

    /**
     * Get file metadata
     */
    public Optional<FileMetaData> getFileMetadata(String fileId) {
        return fileMetaDataRepository.findById(UUID.fromString(fileId));
    }

    /**
     * Get files uploaded by user
     */
    public List<FileMetaData> getFilesByUser(String userId) {
        return fileMetaDataRepository.findByUploadedByOrderByCreatedAtDesc(userId);
    }

    /**
     * Clean up expired files
     */
    @Transactional
    public void cleanupExpiredFiles() {
        List<FileMetaData> expiredFiles = fileMetaDataRepository.findExpiredFiles(LocalDateTime.now());
        
        for (FileMetaData file : expiredFiles) {
            try {
                // Delete from R2
                minioClient.removeObject(
                    RemoveObjectArgs.builder()
                        .bucket(file.getBucketName())
                        .object(file.getObjectKey())
                        .build()
                );
                
                // Delete metadata
                fileMetaDataRepository.delete(file);
                
                log.info("Cleaned up expired file: {}", file.getOriginalFilename());
            } catch (Exception e) {
                log.error("Error cleaning up expired file: {}", file.getId(), e);
            }
        }
    }

    /**
     * Validate uploaded file
     */
    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new RuntimeException("File is empty");
        }

        if (file.getSize() > maxFileSize) {
            throw new RuntimeException("File size exceeds maximum allowed size");
        }

        String contentType = file.getContentType();
        if (contentType == null || !isAllowedContentType(contentType)) {
            throw new RuntimeException("File type not allowed");
        }
    }

    /**
     * Check if content type is allowed
     */
    private boolean isAllowedContentType(String contentType) {
        if (allowedTypes == null || allowedTypes.trim().isEmpty()) {
            return true;
        }

        List<String> allowed = Arrays.asList(allowedTypes.split(","));
        return allowed.stream().anyMatch(type -> contentType.startsWith(type.trim()));
    }

    /**
     * Generate unique object key for file storage
     */
    private String generateObjectKey(String originalFilename) {
        String uuid = UUID.randomUUID().toString();
        String extension = "";
        
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        }
        
        return String.format("files/%s/%s%s", 
                LocalDateTime.now().toLocalDate().toString(), 
                uuid, 
                extension);
    }

    /**
     * Generate file URL
     */
    private String generateFileUrl(String objectKey) {
        return String.format("%s/%s/%s", 
                r2Config.getEndpoint(), 
                r2Config.getBucketName(), 
                objectKey);
    }

    /**
     * Get encryption key for file upload
     */
    private Optional<SecretKey> getEncryptionKey(String chatId, String chatType, String userId) {
        try {
            if ("PRIVATE".equals(chatType)) {
                String[] userIds = chatId.split(":");
                var keyOpt = keyManagementService.getOrCreatePrivateChatKey(userIds[0], userIds[1], userId);
                return Optional.of(keyManagementService.getSecretKey(keyOpt));
            } else if ("GROUP".equals(chatType)) {
                var keyOpt = keyManagementService.getGroupChatKey(chatId);
                if (keyOpt.isPresent()) {
                    return Optional.of(keyManagementService.getSecretKey(keyOpt.get()));
                }
            }
        } catch (Exception e) {
            log.error("Error getting encryption key", e);
        }
        return Optional.empty();
    }

    /**
     * Get decryption key for file download
     */
    private Optional<SecretKey> getDecryptionKey(UUID encryptionKeyId, String userId) {
        try {
            // Check if user has access to this encryption key
            List<EncryptionKey> userKeys = keyManagementService.getUserActiveKeys(userId);
            Optional<EncryptionKey> keyOpt = userKeys.stream()
                    .filter(key -> key.getId().equals(encryptionKeyId))
                    .findFirst();
            
            if (keyOpt.isPresent()) {
                return Optional.of(keyManagementService.getSecretKey(keyOpt.get()));
            }
        } catch (Exception e) {
            log.error("Error getting decryption key", e);
        }
        return Optional.empty();
    }
}
