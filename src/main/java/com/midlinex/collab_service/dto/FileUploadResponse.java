package com.midlinex.collab_service.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileUploadResponse {
    private boolean success;
    private String message;
    private FileMetadataDTO file;
    private String error;

    public static FileUploadResponse success(FileMetadataDTO file) {
        return FileUploadResponse.builder()
                .success(true)
                .message("File uploaded successfully")
                .file(file)
                .build();
    }

    public static FileUploadResponse error(String error) {
        return FileUploadResponse.builder()
                .success(false)
                .error(error)
                .build();
    }
}