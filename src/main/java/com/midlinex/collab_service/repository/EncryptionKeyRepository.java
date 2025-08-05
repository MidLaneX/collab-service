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

    @Query("SELECT e FROM EncryptionKey e WHERE e.chatType = :chatType AND e.chatId = :chatId AND e.isActive = true ORDER BY e.createdAt DESC")
    Optional<EncryptionKey> findActiveByChatTypeAndChatId(
            @Param("chatType") EncryptionKey.ChatType chatType,
            @Param("chatId") String chatId);

    @Query("SELECT e FROM EncryptionKey e WHERE e.chatType = :chatType AND e.chatId = :chatId ORDER BY e.createdAt DESC")
    List<EncryptionKey> findByChatTypeAndChatId(
            @Param("chatType") EncryptionKey.ChatType chatType,
            @Param("chatId") String chatId);

    @Query("SELECT e FROM EncryptionKey e WHERE :userId MEMBER OF e.participants AND e.isActive = true")
    List<EncryptionKey> findActiveKeysByParticipant(@Param("userId") String userId);

    List<EncryptionKey> findByCreatedByOrderByCreatedAtDesc(String createdBy);
}
