package com.midlinex.collab_service.controller;

import com.midlinex.collab_service.dto.FileMetadataDTO;
import com.midlinex.collab_service.dto.FileUploadResponse;
import com.midlinex.collab_service.service.FileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class FileController {

    private final FileService fileService;

    /**
     * Upload file
     */
    @PostMapping("/upload")
    public ResponseEntity<FileUploadResponse> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("userId") UUID userId) {
        
        log.info("Received file upload request: {} from user {}", file.getOriginalFilename(), userId);
        
        FileUploadResponse response = fileService.uploadFile(file, userId);
        
        if (response.isSuccess()) {
            return ResponseEntity.ok(response);
        } else {
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * Download file
     */
    @GetMapping("/download/{fileId}")
    public ResponseEntity<InputStreamResource> downloadFile(
            @PathVariable UUID fileId,
            @RequestParam("userId") UUID userId) {
        
        try {
            // Get file metadata first
            Optional<FileMetadataDTO> fileMetadataOpt = fileService.getFileMetadata(fileId, userId);
            if (fileMetadataOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            FileMetadataDTO fileMetadata = fileMetadataOpt.get();
            
            // Get file stream
            InputStream fileStream = fileService.downloadFile(fileId, userId);
            InputStreamResource resource = new InputStreamResource(fileStream);

            // Prepare headers
            HttpHeaders headers = new HttpHeaders();
            headers.add(HttpHeaders.CONTENT_DISPOSITION, 
                    "attachment; filename=\"" + URLEncoder.encode(fileMetadata.getOriginalFilename(), StandardCharsets.UTF_8) + "\"");
            headers.add(HttpHeaders.CONTENT_TYPE, fileMetadata.getContentType());
            headers.add(HttpHeaders.CONTENT_LENGTH, String.valueOf(fileMetadata.getFileSize()));

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(resource);

        } catch (SecurityException e) {
            log.warn("Access denied for file {} by user {}: {}", fileId, userId, e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            log.error("Failed to download file {}: {}", fileId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * View file in browser (for images, PDFs, etc.)
     */
    @GetMapping("/view/{fileId}")
    public ResponseEntity<InputStreamResource> viewFile(
            @PathVariable UUID fileId,
            @RequestParam("userId") UUID userId) {
        
        try {
            // Get file metadata first
            Optional<FileMetadataDTO> fileMetadataOpt = fileService.getFileMetadata(fileId, userId);
            if (fileMetadataOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            FileMetadataDTO fileMetadata = fileMetadataOpt.get();
            
            // Get file stream
            InputStream fileStream = fileService.downloadFile(fileId, userId);
            InputStreamResource resource = new InputStreamResource(fileStream);

            // Prepare headers for inline viewing
            HttpHeaders headers = new HttpHeaders();
            headers.add(HttpHeaders.CONTENT_DISPOSITION, "inline");
            headers.add(HttpHeaders.CONTENT_TYPE, fileMetadata.getContentType());
            headers.add(HttpHeaders.CONTENT_LENGTH, String.valueOf(fileMetadata.getFileSize()));

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(resource);

        } catch (SecurityException e) {
            log.warn("Access denied for file {} by user {}: {}", fileId, userId, e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            log.error("Failed to view file {}: {}", fileId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get presigned download URL
     */
    @GetMapping("/presigned-url/{fileId}")
    public ResponseEntity<Map<String, String>> getPresignedUrl(
            @PathVariable UUID fileId,
            @RequestParam("userId") UUID userId,
            @RequestParam(value = "expirySeconds", defaultValue = "3600") int expirySeconds) {
        
        try {
            String presignedUrl = fileService.generateDownloadUrl(fileId, userId, expirySeconds);
            return ResponseEntity.ok(Map.of("downloadUrl", presignedUrl));
            
        } catch (SecurityException e) {
            log.warn("Access denied for file {} by user {}: {}", fileId, userId, e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            log.error("Failed to generate presigned URL for file {}: {}", fileId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get file metadata
     */
    @GetMapping("/metadata/{fileId}")
    public ResponseEntity<FileMetadataDTO> getFileMetadata(
            @PathVariable UUID fileId,
            @RequestParam("userId") UUID userId) {
        
        Optional<FileMetadataDTO> fileMetadata = fileService.getFileMetadata(fileId, userId);
        
        if (fileMetadata.isPresent()) {
            return ResponseEntity.ok(fileMetadata.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Get user's uploaded files
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<Page<FileMetadataDTO>> getUserFiles(
            @PathVariable UUID userId,
            @RequestParam("requestingUserId") UUID requestingUserId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        
        // Users can only see their own files
        if (!userId.equals(requestingUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        
        Page<FileMetadataDTO> files = fileService.getUserFiles(userId, page, size);
        return ResponseEntity.ok(files);
    }

    /**
     * Get files accessible by user (owned or shared)
     */
    @GetMapping("/accessible")
    public ResponseEntity<Page<FileMetadataDTO>> getAccessibleFiles(
            @RequestParam("userId") UUID userId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        
        Page<FileMetadataDTO> files = fileService.getAccessibleFiles(userId, page, size);
        return ResponseEntity.ok(files);
    }

    /**
     * Delete file
     */
    @DeleteMapping("/{fileId}")
    public ResponseEntity<Map<String, Object>> deleteFile(
            @PathVariable UUID fileId,
            @RequestParam("userId") UUID userId) {
        
        try {
            boolean deleted = fileService.deleteFile(fileId, userId);
            
            if (deleted) {
                return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "File deleted successfully"
                ));
            } else {
                return ResponseEntity.notFound().build();
            }
            
        } catch (SecurityException e) {
            log.warn("Access denied for deleting file {} by user {}: {}", fileId, userId, e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("success", false, "error", "Access denied"));
        } catch (Exception e) {
            log.error("Failed to delete file {}: {}", fileId, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("success", false, "error", "Failed to delete file"));
        }
    }

    /**
     * Get user's storage statistics
     */
    @GetMapping("/stats/{userId}")
    public ResponseEntity<FileService.FileStorageStats> getStorageStats(
            @PathVariable UUID userId,
            @RequestParam("requestingUserId") UUID requestingUserId) {
        
        // Users can only see their own stats
        if (!userId.equals(requestingUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        
        FileService.FileStorageStats stats = fileService.getUserStorageStats(userId);
        return ResponseEntity.ok(stats);
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "OK", "service", "File Service"));
    }

    /**
     * Test R2 connectivity
     */
    @GetMapping("/test-r2")
    public ResponseEntity<Map<String, Object>> testR2() {
        return fileService.testR2Connection();
    }
}