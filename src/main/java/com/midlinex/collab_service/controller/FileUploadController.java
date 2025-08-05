package com.midlinex.collab_service.controller;

import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.midlinex.collab_service.model.FileMetaData;
import com.midlinex.collab_service.service.FileStorageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*") // Configure appropriately for production
public class FileUploadController {

    private final FileStorageService fileStorageService;

    /**
     * Upload file endpoint
     */
    @PostMapping("/upload")
    public ResponseEntity<Object> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("uploadedBy") String uploadedBy,
            @RequestParam(value = "messageId", required = false) String messageId,
            @RequestParam(value = "encrypt", defaultValue = "true") boolean encrypt,
            @RequestParam(value = "chatId", required = false) String chatId,
            @RequestParam(value = "chatType", required = false) String chatType
    ) {
        try {
            FileMetaData metadata = fileStorageService.uploadFile(
                    file, uploadedBy, messageId, encrypt, chatId, chatType);
            
            return ResponseEntity.ok(new FileUploadResponse(
                    metadata.getId().toString(),
                    metadata.getOriginalFilename(),
                    metadata.getFileUrl(),
                    metadata.getFileSize(),
                    metadata.getContentType(),
                    metadata.getIsEncrypted(),
                    "File uploaded successfully"
            ));
            
        } catch (Exception e) {
            log.error("Error uploading file", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new ErrorResponse("File upload failed: " + e.getMessage()));
        }
    }

    /**
     * Download file endpoint
     */
    @GetMapping("/download/{fileId}")
    public ResponseEntity<byte[]> downloadFile(
            @PathVariable String fileId,
            @RequestParam("userId") String userId
    ) {
        try {
            byte[] fileContent = fileStorageService.downloadFile(fileId, userId);
            Optional<FileMetaData> metadataOpt = fileStorageService.getFileMetadata(fileId);
            
            if (metadataOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            
            FileMetaData metadata = metadataOpt.get();
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(metadata.getContentType()));
            headers.setContentDispositionFormData("attachment", metadata.getOriginalFilename());
            headers.setContentLength(fileContent.length);
            
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(fileContent);
                    
        } catch (Exception e) {
            log.error("Error downloading file", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get file metadata
     */
    @GetMapping("/{fileId}/metadata")
    public ResponseEntity<Object> getFileMetadata(@PathVariable String fileId) {
        try {
            Optional<FileMetaData> metadataOpt = fileStorageService.getFileMetadata(fileId);
            
            if (metadataOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(new ErrorResponse("File not found"));
            }
            
            FileMetaData metadata = metadataOpt.get();
            return ResponseEntity.ok(new FileMetadataResponse(
                    metadata.getId().toString(),
                    metadata.getOriginalFilename(),
                    metadata.getFileSize(),
                    metadata.getContentType(),
                    metadata.getFileUrl(),
                    metadata.getUploadedBy(),
                    metadata.getIsEncrypted(),
                    metadata.getCreatedAt().toString()
            ));
            
        } catch (Exception e) {
            log.error("Error getting file metadata", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new ErrorResponse("Failed to get file metadata"));
        }
    }

    /**
     * Get files uploaded by user
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<FileMetaData>> getUserFiles(@PathVariable String userId) {
        try {
            List<FileMetaData> files = fileStorageService.getFilesByUser(userId);
            return ResponseEntity.ok(files);
            
        } catch (Exception e) {
            log.error("Error getting user files", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Delete file
     */
    @DeleteMapping("/{fileId}")
    public ResponseEntity<Object> deleteFile(
            @PathVariable String fileId,
            @RequestParam("userId") String userId
    ) {
        try {
            fileStorageService.deleteFile(fileId, userId);
            return ResponseEntity.ok(new SuccessResponse("File deleted successfully"));
            
        } catch (Exception e) {
            log.error("Error deleting file", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new ErrorResponse("Failed to delete file: " + e.getMessage()));
        }
    }

    /**
     * Get file preview/thumbnail (for images)
     */
    @GetMapping("/preview/{fileId}")
    public ResponseEntity<byte[]> getFilePreview(
            @PathVariable String fileId,
            @RequestParam("userId") String userId
    ) {
        try {
            Optional<FileMetaData> metadataOpt = fileStorageService.getFileMetadata(fileId);
            
            if (metadataOpt.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            
            FileMetaData metadata = metadataOpt.get();
            
            // Only provide preview for images
            if (!metadata.getContentType().startsWith("image/")) {
                return ResponseEntity.badRequest().build();
            }
            
            byte[] fileContent = fileStorageService.downloadFile(fileId, userId);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(metadata.getContentType()));
            headers.setCacheControl("max-age=3600"); // Cache for 1 hour
            
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(fileContent);
                    
        } catch (Exception e) {
            log.error("Error getting file preview", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    // Response DTOs
    public record FileUploadResponse(
            String fileId,
            String originalFilename,
            String fileUrl,
            Long fileSize,
            String contentType,
            Boolean isEncrypted,
            String message
    ) {}

    public record FileMetadataResponse(
            String fileId,
            String originalFilename,
            Long fileSize,
            String contentType,
            String fileUrl,
            String uploadedBy,
            Boolean isEncrypted,
            String createdAt
    ) {}

    public record ErrorResponse(String error) {}
    public record SuccessResponse(String message) {}
}
