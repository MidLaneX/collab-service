package com.midlinex.collab_service.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.midlinex.collab_service.model.EncryptionKey;

@Repository
public interface EncryptionKeyRepository extends JpaRepository<EncryptionKey, UUID> {

    // Find active key by chat type and chat identifier
    @Query("SELECT e FROM EncryptionKey e WHERE e.chatType = :chatType AND e.chatIdentifier = :chatId AND e.isActive = true")
    Optional<EncryptionKey> findActiveByChatTypeAndChatId(@Param("chatType") String chatType, @Param("chatId") String chatId);

    // Find all keys by chat type and chat identifier
    @Query("SELECT e FROM EncryptionKey e WHERE e.chatType = :chatType AND e.chatIdentifier = :chatId")
    List<EncryptionKey> findByChatTypeAndChatId(@Param("chatType") String chatType, @Param("chatId") String chatId);

    // Find active keys for a participant (by checking if user is the creator or involved in the chat)
    @Query("SELECT DISTINCT e FROM EncryptionKey e WHERE e.createdBy.id = :userId AND e.isActive = true")
    List<EncryptionKey> findActiveKeysByParticipant(@Param("userId") String userId);

    // Find keys by created by user
    List<EncryptionKey> findByCreatedByIdAndIsActiveTrue(String userId);

    // Find expiring keys
    @Query("SELECT e FROM EncryptionKey e WHERE e.expiresAt <= CURRENT_TIMESTAMP AND e.isActive = true")
    List<EncryptionKey> findExpiringKeys();
}
