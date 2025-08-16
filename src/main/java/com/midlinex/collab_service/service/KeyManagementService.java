package com.midlinex.collab_service.service;

import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.midlinex.collab_service.model.EncryptionKey;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.EncryptionKeyRepository;
import com.midlinex.collab_service.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class KeyManagementService {

    private final EncryptionKeyRepository encryptionKeyRepository;
    private final EncryptionService encryptionService;
    private final UserRepository userRepository;

    /**
     * Generate and store a new encryption key for private chat
     */
    @Transactional
    public EncryptionKey generatePrivateChatKey(UUID userId1, UUID userId2, UUID createdBy) {
        try {
            // Create a unique chat ID for private messages (sorted to ensure consistency)
            String chatId = userId1.compareTo(userId2) < 0 ? 
                    userId1 + ":" + userId2 : userId2 + ":" + userId1;

            // Deactivate existing keys for this chat
            deactivateExistingKeys("PRIVATE", chatId);

            SecretKey secretKey = encryptionService.generateKey();
            String keyData = encryptionService.keyToString(secretKey);

            // Get the user who created the key
            Optional<User> createdByUser = userRepository.findById(createdBy);
            if (createdByUser.isEmpty()) {
                throw new RuntimeException("User not found: " + createdBy);
            }

            EncryptionKey encryptionKey = new EncryptionKey();
            encryptionKey.setKeyData(keyData);
            encryptionKey.setChatType("PRIVATE");
            encryptionKey.setChatIdentifier(chatId);
            encryptionKey.setCreatedBy(createdByUser.get());
            encryptionKey.setCreatedAt(Instant.now());
            encryptionKey.setIsActive(true);

            return encryptionKeyRepository.save(encryptionKey);
        } catch (NoSuchAlgorithmException e) {
            log.error("Error generating private chat key", e);
            throw new RuntimeException("Failed to generate encryption key", e);
        }
    }

    /**
     * Generate and store a new encryption key for group chat
     */
    @Transactional
    public EncryptionKey generateGroupChatKey(UUID groupId, List<UUID> participants, UUID createdBy) {
        try {
            // Deactivate existing keys for this group
            deactivateExistingKeys("GROUP", groupId.toString());

            SecretKey secretKey = encryptionService.generateKey();
            String keyData = encryptionService.keyToString(secretKey);

            // Get the user who created the key
            Optional<User> createdByUser = userRepository.findById(createdBy);
            if (createdByUser.isEmpty()) {
                throw new RuntimeException("User not found: " + createdBy);
            }

            EncryptionKey encryptionKey = new EncryptionKey();
            encryptionKey.setKeyData(keyData);
            encryptionKey.setChatType("GROUP");
            encryptionKey.setChatIdentifier(groupId.toString());
            encryptionKey.setCreatedBy(createdByUser.get());
            encryptionKey.setCreatedAt(Instant.now());
            encryptionKey.setIsActive(true);

            return encryptionKeyRepository.save(encryptionKey);
        } catch (NoSuchAlgorithmException e) {
            log.error("Error generating group chat key", e);
            throw new RuntimeException("Failed to generate encryption key", e);
        }
    }

    /**
     * Get active encryption key for private chat
     */
    public Optional<EncryptionKey> getPrivateChatKey(UUID userId1, UUID userId2) {
        String chatId = userId1.compareTo(userId2) < 0 ? 
                userId1 + ":" + userId2 : userId2 + ":" + userId1;
        return encryptionKeyRepository.findActiveByChatTypeAndChatId("PRIVATE", chatId);
    }

    /**
     * Get active encryption key for group chat
     */
    public Optional<EncryptionKey> getGroupChatKey(UUID groupId) {
        return encryptionKeyRepository.findActiveByChatTypeAndChatId("GROUP", groupId.toString());
    }

    /**
     * Get or create encryption key for private chat
     */
    public EncryptionKey getOrCreatePrivateChatKey(UUID userId1, UUID userId2, UUID createdBy) {
        Optional<EncryptionKey> existingKey = getPrivateChatKey(userId1, userId2);
        return existingKey.orElseGet(() -> generatePrivateChatKey(userId1, userId2, createdBy));
    }

    /**
     * Get or create encryption key for group chat
     */
    public EncryptionKey getOrCreateGroupChatKey(UUID groupId, List<UUID> participants, UUID createdBy) {
        Optional<EncryptionKey> existingKey = getGroupChatKey(groupId);
        return existingKey.orElseGet(() -> generateGroupChatKey(groupId, participants, createdBy));
    }

    /**
     * Rotate encryption key (generate new key and deactivate old one)
     */
    @Transactional
    public EncryptionKey rotateKey(UUID keyId, UUID rotatedBy) {
        Optional<EncryptionKey> currentKeyOpt = encryptionKeyRepository.findById(keyId);
        if (currentKeyOpt.isEmpty()) {
            throw new RuntimeException("Encryption key not found: " + keyId);
        }

        EncryptionKey currentKey = currentKeyOpt.get();
        
        // Generate new key
        EncryptionKey newKey;
        if ("PRIVATE".equals(currentKey.getChatType())) {
            String[] idParts = currentKey.getChatIdentifier().split(":");
            UUID[] userIds = new UUID[] { UUID.fromString(idParts[0]), UUID.fromString(idParts[1]) };
         newKey = generatePrivateChatKey(userIds[0], userIds[1], rotatedBy);
        } else {
            newKey = generateGroupChatKey(UUID.fromString(currentKey.getChatIdentifier()), List.of(), rotatedBy);
        }

        // Deactivate current key
        currentKey.setIsActive(false);
        encryptionKeyRepository.save(currentKey);

        return newKey;
    }

    /**
     * Get SecretKey object from EncryptionKey
     */
    public SecretKey getSecretKey(EncryptionKey encryptionKey) {
        return encryptionService.stringToKey(encryptionKey.getKeyData());
    }

    /**
     * Get all active keys for a user
     */
    public List<EncryptionKey> getUserActiveKeys(UUID userId) {
        return encryptionKeyRepository.findActiveKeysByParticipant(userId);
    }

    /**
     * Deactivate existing keys for a chat
     */
    @Transactional
    protected void deactivateExistingKeys(String chatType, String chatId) {
        List<EncryptionKey> existingKeys = encryptionKeyRepository.findByChatTypeAndChatId(chatType, chatId);
        existingKeys.forEach(key -> {
            key.setIsActive(false);
            encryptionKeyRepository.save(key);
        });
    }
}
