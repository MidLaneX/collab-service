package com.midlinex.collab_service.repository;

import com.midlinex.collab_service.model.FileMetadatum;
import com.midlinex.collab_service.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FileMetadataRepository extends JpaRepository<FileMetadatum, UUID> {

    /**
     * Find all files uploaded by a specific user
     */
    Page<FileMetadatum> findByUploadedByOrderByCreatedAtDesc(User uploadedBy, Pageable pageable);

    /**
     * Find all files uploaded by a specific user ID
     */
    @Query("SELECT f FROM FileMetadatum f WHERE f.uploadedBy.id = :userId ORDER BY f.createdAt DESC")
    Page<FileMetadatum> findByUploadedByIdOrderByCreatedAtDesc(@Param("userId") UUID userId, Pageable pageable);

    /**
     * Find file by stored filename
     */
    Optional<FileMetadatum> findByStoredFilename(String storedFilename);

    /**
     * Find file by object key
     */
    Optional<FileMetadatum> findByObjectKey(String objectKey);

    /**
     * Find files by content type prefix (e.g., "image/" for all images)
     */
    @Query("SELECT f FROM FileMetadatum f WHERE f.contentType LIKE :contentTypePrefix% ORDER BY f.createdAt DESC")
    List<FileMetadatum> findByContentTypeStartingWith(@Param("contentTypePrefix") String contentTypePrefix);

    /**
     * Find files by original filename containing search term
     */
    @Query("SELECT f FROM FileMetadatum f WHERE LOWER(f.originalFilename) LIKE LOWER(CONCAT('%', :searchTerm, '%')) ORDER BY f.createdAt DESC")
    List<FileMetadatum> findByOriginalFilenameContainingIgnoreCase(@Param("searchTerm") String searchTerm);

    /**
     * Find files larger than specified size
     */
    @Query("SELECT f FROM FileMetadatum f WHERE f.fileSize > :minSize ORDER BY f.fileSize DESC")
    List<FileMetadatum> findByFileSizeGreaterThan(@Param("minSize") Long minSize);

    /**
     * Check if user has access to file (either owner or shared via message)
     */
    @Query("SELECT CASE WHEN COUNT(f) > 0 THEN true ELSE false END FROM FileMetadatum f " +
           "WHERE f.id = :fileId AND (" +
           "f.uploadedBy.id = :userId OR " +
           "EXISTS (SELECT 1 FROM PrivateChatMessage pm WHERE pm.id = f.privateMessage.id AND (pm.sender.id = :userId OR pm.recipient.id = :userId)) OR " +
           "EXISTS (SELECT 1 FROM GroupChatMessage gm JOIN GroupMember gm2 ON gm.group.id = gm2.group.id WHERE gm.id = f.groupMessage.id AND gm2.user.id = :userId)" +
           ")")
    boolean hasUserAccessToFile(@Param("fileId") UUID fileId, @Param("userId") UUID userId);

    /**
     * Check if user is the uploader of the file
     */
    @Query("SELECT CASE WHEN COUNT(f) > 0 THEN true ELSE false END FROM FileMetadatum f " +
           "WHERE f.id = :fileId AND f.uploadedBy.id = :userId")
    boolean isFileUploadedByUser(@Param("fileId") UUID fileId, @Param("userId") UUID userId);

    /**
     * Check if user has access to file via private messages
     */
    @Query("SELECT CASE WHEN COUNT(pm) > 0 THEN true ELSE false END " +
           "FROM FileMetadatum f JOIN f.privateMessage pm " +
           "WHERE f.id = :fileId AND (pm.sender.id = :userId OR pm.recipient.id = :userId)")
    boolean hasAccessViaPrivateMessage(@Param("fileId") UUID fileId, @Param("userId") UUID userId);

    /**
     * Check if user has access to file via group messages
     */
    @Query("SELECT CASE WHEN COUNT(gm) > 0 THEN true ELSE false END " +
           "FROM FileMetadatum f JOIN f.groupMessage gm JOIN GroupMember gmember ON gm.group.id = gmember.group.id " +
           "WHERE f.id = :fileId AND gmember.user.id = :userId")
    boolean hasAccessViaGroupMessage(@Param("fileId") UUID fileId, @Param("userId") UUID userId);

    /**
     * Find files accessible by user (owned or shared via messages)
     */
    @Query("SELECT DISTINCT f FROM FileMetadatum f " +
           "WHERE f.uploadedBy.id = :userId OR " +
           "EXISTS (SELECT 1 FROM PrivateChatMessage pm WHERE pm.id = f.privateMessage.id AND (pm.sender.id = :userId OR pm.recipient.id = :userId)) OR " +
           "EXISTS (SELECT 1 FROM GroupChatMessage gm JOIN GroupMember gm2 ON gm.group.id = gm2.group.id WHERE gm.id = f.groupMessage.id AND gm2.user.id = :userId) " +
           "ORDER BY f.createdAt DESC")
    Page<FileMetadatum> findFilesAccessibleByUser(@Param("userId") UUID userId, Pageable pageable);

    /**
     * Find files by message ID (private chat)
     */
    List<FileMetadatum> findByPrivateMessageId(UUID messageId);

    /**
     * Find files by message ID (group chat)
     */
    List<FileMetadatum> findByGroupMessageId(UUID messageId);

    /**
     * Count files uploaded by user
     */
    @Query("SELECT COUNT(f) FROM FileMetadatum f WHERE f.uploadedBy.id = :userId")
    long countByUploadedById(@Param("userId") UUID userId);

    /**
     * Calculate total file size by user
     */
    @Query("SELECT COALESCE(SUM(f.fileSize), 0) FROM FileMetadatum f WHERE f.uploadedBy.id = :userId")
    long getTotalFileSizeByUserId(@Param("userId") UUID userId);

    /**
     * Find file by URL and uploader
     */
    Optional<FileMetadatum> findByFileUrlAndUploadedBy_Id(String fileUrl, UUID uploaderId);

    /**
     * Find file by ID and uploader ID (used during message sending)
     */
    Optional<FileMetadatum> findByIdAndUploadedBy_Id(UUID fileId, UUID uploaderId);
}