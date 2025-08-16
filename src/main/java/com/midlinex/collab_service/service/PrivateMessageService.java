package com.midlinex.collab_service.service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.midlinex.collab_service.dto.ChatMessageDTO;
import com.midlinex.collab_service.model.EncryptionKey;
import com.midlinex.collab_service.model.PrivateChatMessage;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.PrivateChatMessageRepository;
import com.midlinex.collab_service.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class PrivateMessageService {

    private final PrivateChatMessageRepository privateMessageRepository;
    private final UserRepository userRepository;
    private final KeyManagementService keyManagementService;
    private final EncryptionService encryptionService;

    /**
     * Save a private message with encryption
     */
    @Transactional
    public ChatMessageDTO savePrivateMessage(ChatMessageDTO messageDto) {
        try {
            // Log incoming IDs for debugging
            log.info("savePrivateMessage called with senderId: {} recipientId: {}", messageDto.getSenderId(), messageDto.getRecipientId());

            // Get users
            Optional<User> senderOpt = userRepository.findById(messageDto.getSenderId());
            Optional<User> recipientOpt = userRepository.findById(messageDto.getRecipientId());

            if (senderOpt.isEmpty() || recipientOpt.isEmpty()) {
                log.error("User lookup failed. senderId: {} recipientId: {}", messageDto.getSenderId(), messageDto.getRecipientId());
                throw new RuntimeException("Sender or recipient not found");
            }

            User sender = senderOpt.get();
            User recipient = recipientOpt.get();

            // Get or create encryption key for private chat
            EncryptionKey encryptionKey = keyManagementService.getOrCreatePrivateChatKey(
                    messageDto.getSenderId(), messageDto.getRecipientId(), messageDto.getSenderId());

            // Encrypt the message content
            SecretKey secretKey = keyManagementService.getSecretKey(encryptionKey);
            String encryptedContent = encryptionService.encrypt(messageDto.getContent(), secretKey);

            // Create and save the message entity
            PrivateChatMessage message = new PrivateChatMessage();
            
            message.setId(UUID.randomUUID());
            message.setSender(sender);
            message.setRecipient(recipient);
            message.setEncryptedContent(encryptedContent);
            message.setType(messageDto.getType().name());
            message.setEncryptionKey(encryptionKey);
            message.setCreatedAt(Instant.now());
            message.setIsEdited(false);

            PrivateChatMessage savedMessage = privateMessageRepository.save(message);

            // Convert back to DTO
            return convertToDTO(savedMessage, messageDto.getContent()); // Pass original content for response

        } catch (Exception e) {
            log.error("Error saving private message", e);
            throw new RuntimeException("Failed to save private message", e);
        }
    }

    /**
     * Get private messages between two users with decryption
     */
    public Page<ChatMessageDTO> getPrivateMessages(UUID userId1, UUID userId2, Pageable pageable) {
        Page<PrivateChatMessage> messages = privateMessageRepository.findPrivateMessagesBetweenUsers(userId1, userId2, pageable);
        
        return messages.map(this::convertToDTOWithDecryption);
    }

    /**
     * Mark message as delivered
     */
    @Transactional
    public void markAsDelivered(String messageId) {
        Optional<PrivateChatMessage> messageOpt = privateMessageRepository.findById(UUID.fromString(messageId));
        messageOpt.ifPresent(message -> {
            if (message.getDeliveredAt() == null) {
                message.setDeliveredAt(Instant.now());
                privateMessageRepository.save(message);
            }
        });
    }

    /**
     * Mark message as read
     */
    @Transactional
    public void markAsRead(UUID messageId) {
        Optional<PrivateChatMessage> messageOpt = privateMessageRepository.findById(messageId);
        messageOpt.ifPresent(message -> {
            if (message.getReadAt() == null) {
                message.setReadAt(Instant.now());
                if (message.getDeliveredAt() == null) {
                    message.setDeliveredAt(Instant.now());
                }
                privateMessageRepository.save(message);
            }
        });
    }

    /**
     * Edit a message
     */
    @Transactional
    public ChatMessageDTO editMessage(UUID messageId, String newContent, UUID userId) {
        Optional<PrivateChatMessage> messageOpt = privateMessageRepository.findById(messageId);
        if (messageOpt.isEmpty()) {
            throw new RuntimeException("Message not found: " + messageId);
        }

        PrivateChatMessage message = messageOpt.get();
        
        // Check if user is authorized to edit
        if (!message.getSender().getId().equals(userId)) {
            throw new RuntimeException("Unauthorized to edit message");
        }

        try {
            // Get encryption key
            Optional<EncryptionKey> keyOpt = keyManagementService.getPrivateChatKey(
                    message.getSender().getId(), message.getRecipient().getId());

            if (keyOpt.isEmpty()) {
                throw new RuntimeException("Encryption key not found for message");
            }

            // Encrypt new content
            SecretKey secretKey = keyManagementService.getSecretKey(keyOpt.get());
            String encryptedContent = encryptionService.encrypt(newContent, secretKey);

            // Update message
            message.setEncryptedContent(encryptedContent);
            message.setIsEdited(true);
            message.setEditedAt(Instant.now());

            PrivateChatMessage savedMessage = privateMessageRepository.save(message);
            return convertToDTO(savedMessage, newContent);

        } catch (Exception e) {
            log.error("Error editing message", e);
            throw new RuntimeException("Failed to edit message", e);
        }
    }

    /**
     * Delete a message
     */
    @Transactional
    public void deleteMessage(UUID messageId, UUID userId) {
        Optional<PrivateChatMessage> messageOpt = privateMessageRepository.findById(messageId);
        if (messageOpt.isEmpty()) {
            throw new RuntimeException("Message not found: " + messageId);
        }

        PrivateChatMessage message = messageOpt.get();
        
        // Check if user is authorized to delete
        if (!message.getSender().getId().equals(userId)) {
            throw new RuntimeException("Unauthorized to delete message");
        }

        privateMessageRepository.delete(message);
    }

    /**
     * Convert entity to DTO with decryption
     */
    private ChatMessageDTO convertToDTOWithDecryption(PrivateChatMessage message) {
        String decryptedContent = null;
        
        try {
            if (message.getEncryptionKey() != null) {
                SecretKey secretKey = keyManagementService.getSecretKey(message.getEncryptionKey());
                decryptedContent = encryptionService.decrypt(message.getEncryptedContent(), secretKey);
            }
        } catch (Exception e) {
            log.error("Error decrypting message content", e);
            decryptedContent = "[Decryption failed]";
        }

        return convertToDTO(message, decryptedContent);
    }

    /**
     * Convert entity to DTO
     */
    private ChatMessageDTO convertToDTO(PrivateChatMessage message, String content) {
        return ChatMessageDTO.builder()
                .id(message.getId())
                .senderId(message.getSender().getId())
                .recipientId(message.getRecipient().getId())
                .content(content)
                .encryptedContent(message.getEncryptedContent())
                .type(ChatMessageDTO.MessageType.valueOf(message.getType()))
                .chatType(ChatMessageDTO.ChatType.PRIVATE)
                .encryptionKeyId(message.getEncryptionKey() != null ? message.getEncryptionKey().getId() : null)
                .createdAt(message.getCreatedAt())
                .deliveredAt(message.getDeliveredAt())
                .readAt(message.getReadAt())
                .isEdited(message.getIsEdited())
                .editedAt(message.getEditedAt())
                .chatId(generateChatId(message.getSender().getId(), message.getRecipient().getId()))
                .build();
    }

    /**
     * Generate consistent chat ID for private conversations
     */
    private String generateChatId(UUID userId1, UUID userId2) {
        return userId1.compareTo(userId2) < 0 ? userId1 + ":" + userId2 : userId2 + ":" + userId1;
    }
}
