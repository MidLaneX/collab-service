package com.midlinex.collab_service.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.midlinex.collab_service.model.ChatMessage;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

    // Find private messages between two users
    @Query("SELECT m FROM ChatMessage m WHERE " +
           "m.chatType = 'PRIVATE' AND " +
           "((m.senderId = :userId1 AND m.recipientId = :userId2) OR " +
           "(m.senderId = :userId2 AND m.recipientId = :userId1)) " +
           "ORDER BY m.createdAt DESC")
    Page<ChatMessage> findPrivateMessagesBetweenUsers(
            @Param("userId1") String userId1, 
            @Param("userId2") String userId2, 
            Pageable pageable);

    // Find group messages
    @Query("SELECT m FROM ChatMessage m WHERE " +
           "m.chatType = 'GROUP' AND m.groupId = :groupId " +
           "ORDER BY m.createdAt DESC")
    Page<ChatMessage> findGroupMessages(
            @Param("groupId") String groupId, 
            Pageable pageable);

    // Find messages by sender
    List<ChatMessage> findBySenderIdOrderByCreatedAtDesc(String senderId);

    // Find messages after a certain timestamp
    @Query("SELECT m FROM ChatMessage m WHERE " +
           "m.createdAt > :timestamp AND " +
           "((m.chatType = 'PRIVATE' AND " +
           "((m.senderId = :userId AND m.recipientId = :recipientId) OR " +
           "(m.senderId = :recipientId AND m.recipientId = :userId))) OR " +
           "(m.chatType = 'GROUP' AND m.groupId = :groupId)) " +
           "ORDER BY m.createdAt ASC")
    List<ChatMessage> findNewMessages(
            @Param("userId") String userId,
            @Param("recipientId") String recipientId,
            @Param("groupId") String groupId,
            @Param("timestamp") LocalDateTime timestamp);

    // Find unread messages for a user
    @Query("SELECT m FROM ChatMessage m WHERE " +
           "m.readAt IS NULL AND " +
           "((m.chatType = 'PRIVATE' AND m.recipientId = :userId) OR " +
           "(m.chatType = 'GROUP' AND m.groupId IN :groupIds AND m.senderId != :userId))")
    List<ChatMessage> findUnreadMessages(
            @Param("userId") String userId,
            @Param("groupIds") List<String> groupIds);

    // Count unread messages
    @Query("SELECT COUNT(m) FROM ChatMessage m WHERE " +
           "m.readAt IS NULL AND " +
           "((m.chatType = 'PRIVATE' AND m.recipientId = :userId) OR " +
           "(m.chatType = 'GROUP' AND m.groupId IN :groupIds AND m.senderId != :userId))")
    Long countUnreadMessages(
            @Param("userId") String userId,
            @Param("groupIds") List<String> groupIds);

    // Find messages with files
    List<ChatMessage> findByTypeAndFileUrlIsNotNullOrderByCreatedAtDesc(ChatMessage.MessageType type);
}
