package com.midlinex.collab_service.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.midlinex.collab_service.model.PrivateChatMessage;

@Repository
public interface PrivateChatMessageRepository extends JpaRepository<PrivateChatMessage, UUID> {

    // Find private messages between two users
    @Query("SELECT m FROM PrivateChatMessage m WHERE " +
           "((m.sender.id = :userId1 AND m.recipient.id = :userId2) OR " +
           "(m.sender.id = :userId2 AND m.recipient.id = :userId1)) " +
           "ORDER BY m.createdAt DESC")
    Page<PrivateChatMessage> findPrivateMessagesBetweenUsers(
            @Param("userId1") String userId1, 
            @Param("userId2") String userId2, 
            Pageable pageable);

    // Find messages by sender
    List<PrivateChatMessage> findBySenderIdOrderByCreatedAtDesc(String senderId);

    // Find messages after a certain timestamp
    @Query("SELECT m FROM PrivateChatMessage m WHERE " +
           "m.createdAt > :timestamp AND " +
           "((m.sender.id = :userId AND m.recipient.id = :recipientId) OR " +
           "(m.sender.id = :recipientId AND m.recipient.id = :userId)) " +
           "ORDER BY m.createdAt ASC")
    List<PrivateChatMessage> findNewMessages(
            @Param("userId") String userId,
            @Param("recipientId") String recipientId,
            @Param("timestamp") Instant timestamp);

    // Find unread messages for a user
    @Query("SELECT m FROM PrivateChatMessage m WHERE " +
           "m.readAt IS NULL AND m.recipient.id = :userId")
    List<PrivateChatMessage> findUnreadMessages(@Param("userId") String userId);

    // Count unread messages
    @Query("SELECT COUNT(m) FROM PrivateChatMessage m WHERE " +
           "m.readAt IS NULL AND m.recipient.id = :userId")
    Long countUnreadMessages(@Param("userId") String userId);

    // Find messages with files
    List<PrivateChatMessage> findByTypeOrderByCreatedAtDesc(String type);
}
