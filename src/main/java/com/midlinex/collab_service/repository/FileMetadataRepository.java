package com.midlinex.collab_service.repository;

import com.midlinex.collab_service.model.FileMetadatum;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FileMetadataRepository extends JpaRepository<FileMetadatum, UUID> {
    
    /**
     * Find all files uploaded by a specific user
     */
    List<FileMetadatum> findByUploadedById(UUID userId);
    
    /**
     * Find all files associated with a private message
     */
    List<FileMetadatum> findByPrivateMessageId(UUID messageId);
    
    /**
     * Find all files associated with a group message
     */
    List<FileMetadatum> findByGroupMessageId(UUID messageId);
    
    /**
     * Find file by object key
     */
    Optional<FileMetadatum> findByObjectKey(String objectKey);
    
    /**
     * Find all files in a specific bucket
     */
    List<FileMetadatum> findByBucketName(String bucketName);
}
