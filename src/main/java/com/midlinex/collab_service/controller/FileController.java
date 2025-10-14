package com.midlinex.collab_service.controller;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.midlinex.collab_service.model.FileMetadatum;
import com.midlinex.collab_service.service.FileStorageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
@Slf4j
public class FileController {

    private final FileStorageService fileStorageService;

    /**
     * Upload file to Cloudflare R2
     * 
     * @param file   The file to upload
     * @param userId The ID of the user uploading the file
     * @param messageId Optional message ID to link the file to
     * @param messageType Optional message type (PRIVATE or GROUP)
     * @return Response with file metadata
     */
    @PostMapping("/upload")
    public ResponseEntity<Map<String, Object>> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("userId") UUID userId,
            @RequestParam(value = "messageId", required = false) UUID messageId,
            @RequestParam(value = "messageType", required = false) String messageType) {
        try {
            log.info("Received file upload request: {} from user: {}, messageId: {}, messageType: {}", 
                    file.getOriginalFilename(), userId, messageId, messageType);
            
            // Validate file
            if (file.isEmpty()) {
                log.warn("Empty file upload attempt");
                return ResponseEntity.badRequest()
                        .body(createErrorResponse("File is empty"));
            }

            // Upload file
            FileMetadatum fileMetadata = fileStorageService.uploadFile(file, userId);

            // Link file to message if messageId provided
            if (messageId != null && messageType != null) {
                fileMetadata = fileStorageService.linkFileToMessage(
                        fileMetadata.getId(), messageId, messageType);
            }

            log.info("File uploaded successfully: {}", fileMetadata.getId());

            // Create response
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "File uploaded successfully");
            response.put("file", createFileResponse(fileMetadata));

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            log.error("Invalid upload request", e);
            return ResponseEntity.badRequest()
                    .body(createErrorResponse(e.getMessage()));
        } catch (IOException e) {
            log.error("Error uploading file", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Failed to upload file: " + e.getMessage()));
        } catch (Exception e) {
            log.error("Unexpected error during file upload", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("An unexpected error occurred"));
        }
    }

    /**
     * Download file from Cloudflare R2
     * 
     * @param fileId The ID of the file to download
     * @return File content as stream
     */
    @GetMapping("/download/{fileId}")
    public ResponseEntity<Resource> downloadFile(@PathVariable UUID fileId) {
        try {
            log.info("Received file download request for file: {}", fileId);

            // Get file metadata
            FileMetadatum fileMetadata = fileStorageService.getFileMetadata(fileId);

            // Download file
            InputStream fileStream = fileStorageService.downloadFile(fileId);
            InputStreamResource resource = new InputStreamResource(fileStream);

            log.info("File download successful: {}", fileId);

            // Return file with appropriate headers
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, 
                            "attachment; filename=\"" + fileMetadata.getOriginalFilename() + "\"")
                    .contentType(MediaType.parseMediaType(fileMetadata.getContentType()))
                    .contentLength(fileMetadata.getFileSize())
                    .body(resource);

        } catch (IllegalArgumentException e) {
            log.error("File not found", e);
            return ResponseEntity.notFound().build();
        } catch (IOException e) {
            log.error("Error downloading file", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        } catch (Exception e) {
            log.error("Unexpected error during file download", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get file metadata
     * 
     * @param fileId The ID of the file
     * @return File metadata
     */
    @GetMapping("/{fileId}")
    public ResponseEntity<Map<String, Object>> getFileMetadata(@PathVariable UUID fileId) {
        try {
            log.info("Received file metadata request for file: {}", fileId);

            FileMetadatum fileMetadata = fileStorageService.getFileMetadata(fileId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("file", createFileResponse(fileMetadata));

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            log.error("File not found", e);
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            log.error("Unexpected error retrieving file metadata", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Failed to retrieve file metadata"));
        }
    }

    /**
     * Get all files uploaded by a user
     * 
     * @param userId The user ID
     * @return List of file metadata
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<Map<String, Object>> getUserFiles(@PathVariable UUID userId) {
        try {
            log.info("Received request for user files: {}", userId);

            List<FileMetadatum> files = fileStorageService.getUserFiles(userId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("files", files.stream().map(this::createFileResponse).toList());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error retrieving user files", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Failed to retrieve user files"));
        }
    }

    /**
     * Delete file
     * 
     * @param fileId The ID of the file to delete
     * @return Success response
     */
    @DeleteMapping("/{fileId}")
    public ResponseEntity<Map<String, Object>> deleteFile(@PathVariable UUID fileId) {
        try {
            log.info("Received file deletion request for file: {}", fileId);

            fileStorageService.deleteFile(fileId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "File deleted successfully");

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            log.error("File not found", e);
            return ResponseEntity.notFound().build();
        } catch (IOException e) {
            log.error("Error deleting file", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Failed to delete file: " + e.getMessage()));
        } catch (Exception e) {
            log.error("Unexpected error during file deletion", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("An unexpected error occurred"));
        }
    }

    /**
     * Generate presigned URL for file access
     * 
     * @param fileId        The ID of the file
     * @param expiryMinutes Expiry time in minutes (default 60)
     * @return Presigned URL
     */
    @GetMapping("/{fileId}/presigned-url")
    public ResponseEntity<Map<String, Object>> getPresignedUrl(
            @PathVariable UUID fileId,
            @RequestParam(defaultValue = "60") int expiryMinutes) {
        try {
            log.info("Generating presigned URL for file: {} with expiry: {} minutes", fileId, expiryMinutes);

            String presignedUrl = fileStorageService.generatePresignedUrl(fileId, expiryMinutes);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("presignedUrl", presignedUrl);
            response.put("expiryMinutes", expiryMinutes);

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            log.error("File not found", e);
            return ResponseEntity.notFound().build();
        } catch (IOException e) {
            log.error("Error generating presigned URL", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Failed to generate presigned URL: " + e.getMessage()));
        } catch (Exception e) {
            log.error("Unexpected error generating presigned URL", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("An unexpected error occurred"));
        }
    }

    /**
     * Create file response object
     */
    private Map<String, Object> createFileResponse(FileMetadatum fileMetadata) {
        Map<String, Object> fileResponse = new HashMap<>();
        fileResponse.put("id", fileMetadata.getId().toString());
        fileResponse.put("originalFilename", fileMetadata.getOriginalFilename());
        fileResponse.put("storedFilename", fileMetadata.getStoredFilename());
        fileResponse.put("fileSize", fileMetadata.getFileSize());
        fileResponse.put("contentType", fileMetadata.getContentType());
        fileResponse.put("fileUrl", fileMetadata.getFileUrl());
        fileResponse.put("bucketName", fileMetadata.getBucketName());
        fileResponse.put("objectKey", fileMetadata.getObjectKey());
        fileResponse.put("uploadedById", fileMetadata.getUploadedBy().getId().toString());
        fileResponse.put("uploadedByUsername", fileMetadata.getUploadedBy().getUsername());
        fileResponse.put("isEncrypted", fileMetadata.getIsEncrypted());
        fileResponse.put("createdAt", fileMetadata.getCreatedAt().toString());
        if (fileMetadata.getExpiresAt() != null) {
            fileResponse.put("expiresAt", fileMetadata.getExpiresAt().toString());
        }
        return fileResponse;
    }

    /**
     * Create error response
     */
    private Map<String, Object> createErrorResponse(String error) {
        Map<String, Object> response = new HashMap<>();
        response.put("success", false);
        response.put("error", error);
        return response;
    }
}
