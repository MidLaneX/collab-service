package com.midlinex.collab_service.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.midlinex.collab_service.model.FileMetaData;

@Repository
public interface FileMetaDataRepository extends JpaRepository<FileMetaData, UUID> {

    Optional<FileMetaData> findByObjectKey(String objectKey);
    
    List<FileMetaData> findByUploadedByOrderByCreatedAtDesc(String uploadedBy);
    
    List<FileMetaData> findByMessageId(UUID messageId);
    
    @Query("SELECT f FROM FileMetaData f WHERE f.expiresAt IS NOT NULL AND f.expiresAt < :now")
    List<FileMetaData> findExpiredFiles(@Param("now") LocalDateTime now);
    
    @Query("SELECT f FROM FileMetaData f WHERE f.contentType LIKE :contentTypePattern ORDER BY f.createdAt DESC")
    List<FileMetaData> findByContentTypePattern(@Param("contentTypePattern") String contentTypePattern);
    
    // Find files uploaded in a specific time range
    @Query("SELECT f FROM FileMetaData f WHERE f.createdAt BETWEEN :startDate AND :endDate ORDER BY f.createdAt DESC")
    List<FileMetaData> findByDateRange(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);
}
