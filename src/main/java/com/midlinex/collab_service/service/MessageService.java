package com.midlinex.collab_service.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.midlinex.collab_service.model.ChatMessage;
import com.midlinex.collab_service.model.EncryptionKey;
import com.midlinex.collab_service.repository.ChatMessageRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class MessageService {

    private final ChatMessageRepository chatMessageRepository;
    private final KeyManagementService keyManagementService;
    private final EncryptionService encryptionService;

    /**
     * Save a private message with encryption
     */
    @Transactional
    public ChatMessage savePrivateMessage(ChatMessage message) {
        try {
            // Get or create encryption key for private chat
            EncryptionKey encryptionKey = keyManagementService.getOrCreatePrivateChatKey(
                    message.getSenderId(), message.getRecipientId(), message.getSenderId());

            // Encrypt the message content
            SecretKey secretKey = keyManagementService.getSecretKey(encryptionKey);
            String encryptedContent = encryptionService.encrypt(message.getContent(), secretKey);

            // Set encrypted content and key reference
            message.setEncryptedContent(encryptedContent);
            message.setEncryptionKeyId(encryptionKey.getId());
            message.setChatType(ChatMessage.ChatType.PRIVATE);
            message.setCreatedAt(LocalDateTime.now());

            return chatMessageRepository.save(message);
        } catch (Exception e) {
            log.error("Error saving private message", e);
            throw new RuntimeException("Failed to save private message", e);
        }
    }

    /**
     * Save a group message with encryption
     */
    @Transactional
    public ChatMessage saveGroupMessage(ChatMessage message) {
        try {
            // Get or create encryption key for group chat
            EncryptionKey encryptionKey = keyManagementService.getOrCreateGroupChatKey(
                    message.getGroupId(), message.getRecipientIds(), message.getSenderId());

            // Encrypt the message content
            SecretKey secretKey = keyManagementService.getSecretKey(encryptionKey);
            String encryptedContent = encryptionService.encrypt(message.getContent(), secretKey);

            // Set encrypted content and key reference
            message.setEncryptedContent(encryptedContent);
            message.setEncryptionKeyId(encryptionKey.getId());
            message.setChatType(ChatMessage.ChatType.GROUP);
            message.setCreatedAt(LocalDateTime.now());

            return chatMessageRepository.save(message);
        } catch (Exception e) {
            log.error("Error saving group message", e);
            throw new RuntimeException("Failed to save group message", e);
        }
    }

    /**
     * Get private messages between two users with decryption
     */
    public Page<ChatMessage> getPrivateMessages(String userId1, String userId2, Pageable pageable) {
        Page<ChatMessage> messages = chatMessageRepository.findPrivateMessagesBetweenUsers(userId1, userId2, pageable);
        
        // Decrypt messages
        messages.getContent().forEach(this::decryptMessage);
        
        return messages;
    }

    /**
     * Get group messages with decryption
     */
    public Page<ChatMessage> getGroupMessages(String groupId, Pageable pageable) {
        Page<ChatMessage> messages = chatMessageRepository.findGroupMessages(groupId, pageable);
        
        // Decrypt messages
        messages.getContent().forEach(this::decryptMessage);
        
        return messages;
    }

    /**
     * Get a message by ID with decryption
     */
    public Optional<ChatMessage> getMessageById(String messageId) {
        Optional<ChatMessage> messageOpt = chatMessageRepository.findById(UUID.fromString(messageId));
        messageOpt.ifPresent(this::decryptMessage);
        return messageOpt;
    }

    /**
     * Mark message as delivered
     */
    @Transactional
    public void markAsDelivered(String messageId) {
        Optional<ChatMessage> messageOpt = chatMessageRepository.findById(UUID.fromString(messageId));
        messageOpt.ifPresent(message -> {
            if (message.getDeliveredAt() == null) {
                message.setDeliveredAt(LocalDateTime.now());
                chatMessageRepository.save(message);
            }
        });
    }

    /**
     * Mark message as read
     */
    @Transactional
    public void markAsRead(String messageId) {
        Optional<ChatMessage> messageOpt = chatMessageRepository.findById(UUID.fromString(messageId));
        messageOpt.ifPresent(message -> {
            if (message.getReadAt() == null) {
                message.setReadAt(LocalDateTime.now());
                if (message.getDeliveredAt() == null) {
                    message.setDeliveredAt(LocalDateTime.now());
                }
                chatMessageRepository.save(message);
            }
        });
    }

    /**
     * Edit a message
     */
    @Transactional
    public ChatMessage editMessage(String messageId, String newContent, String userId) {
        Optional<ChatMessage> messageOpt = chatMessageRepository.findById(UUID.fromString(messageId));
        if (messageOpt.isEmpty()) {
            throw new RuntimeException("Message not found: " + messageId);
        }

        ChatMessage message = messageOpt.get();
        
        // Check if user is authorized to edit
        if (!message.getSenderId().equals(userId)) {
            throw new RuntimeException("Unauthorized to edit message");
        }

        try {
            // Get encryption key
            Optional<EncryptionKey> keyOpt = keyManagementService.getPrivateChatKey(
                    message.getSenderId(), message.getRecipientId());
            
            if (message.getChatType() == ChatMessage.ChatType.GROUP) {
                keyOpt = keyManagementService.getGroupChatKey(message.getGroupId());
            }

            if (keyOpt.isEmpty()) {
                throw new RuntimeException("Encryption key not found for message");
            }

            // Encrypt new content
            SecretKey secretKey = keyManagementService.getSecretKey(keyOpt.get());
            String encryptedContent = encryptionService.encrypt(newContent, secretKey);

            // Update message
            message.setContent(newContent);
            message.setEncryptedContent(encryptedContent);
            message.setIsEdited(true);
            message.setEditedAt(LocalDateTime.now());

            return chatMessageRepository.save(message);
        } catch (Exception e) {
            log.error("Error editing message", e);
            throw new RuntimeException("Failed to edit message", e);
        }
    }

    /**
     * Get unread message count for a user
     */
    public Long getUnreadMessageCount(String userId, List<String> groupIds) {
        return chatMessageRepository.countUnreadMessages(userId, groupIds);
    }

    /**
     * Get unread messages for a user
     */
    public List<ChatMessage> getUnreadMessages(String userId, List<String> groupIds) {
        List<ChatMessage> messages = chatMessageRepository.findUnreadMessages(userId, groupIds);
        messages.forEach(this::decryptMessage);
        return messages;
    }

    /**
     * Delete a message
     */
    @Transactional
    public void deleteMessage(String messageId, String userId) {
        Optional<ChatMessage> messageOpt = chatMessageRepository.findById(UUID.fromString(messageId));
        if (messageOpt.isEmpty()) {
            throw new RuntimeException("Message not found: " + messageId);
        }

        ChatMessage message = messageOpt.get();
        
        // Check if user is authorized to delete
        if (!message.getSenderId().equals(userId)) {
            throw new RuntimeException("Unauthorized to delete message");
        }

        chatMessageRepository.delete(message);
    }

    /**
     * Decrypt a message using its encryption key
     */
    private void decryptMessage(ChatMessage message) {
        try {
            if (message.getEncryptedContent() != null && message.getEncryptionKeyId() != null) {
                // Get encryption key
                Optional<EncryptionKey> keyOpt;
                if (message.getChatType() == ChatMessage.ChatType.PRIVATE) {
                    keyOpt = keyManagementService.getPrivateChatKey(
                            message.getSenderId(), message.getRecipientId());
                } else {
                    keyOpt = keyManagementService.getGroupChatKey(message.getGroupId());
                }

                if (keyOpt.isPresent()) {
                    SecretKey secretKey = keyManagementService.getSecretKey(keyOpt.get());
                    String decryptedContent = encryptionService.decrypt(message.getEncryptedContent(), secretKey);
                    message.setContent(decryptedContent);
                } else {
                    log.warn("Encryption key not found for message: {}", message.getId());
                    message.setContent("[Encrypted - Key not available]");
                }
            }
        } catch (Exception e) {
            log.error("Error decrypting message: {}", message.getId(), e);
            message.setContent("[Decryption failed]");
        }
    }
}
