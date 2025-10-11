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
import com.midlinex.collab_service.model.FileMetadatum;
import com.midlinex.collab_service.model.PrivateChatMessage;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.FileMetadataRepository;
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
    private final FileMetadataRepository fileMetadataRepository;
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

            // Handle file attachment if present
            if (messageDto.getFileId() != null) {
                Optional<FileMetadatum> fileOpt = fileMetadataRepository.findById(messageDto.getFileId());
                if (fileOpt.isPresent()) {
                    message.setFile(fileOpt.get());
                    log.info("Linked file {} to message", messageDto.getFileId());
                } else {
                    log.warn("File {} not found for message", messageDto.getFileId());
                }
            }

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
    @Transactional(readOnly = true)
    public Page<ChatMessageDTO> getPrivateMessages(UUID userId1, UUID userId2, Pageable pageable) {
        log.info("Getting private messages between users: {} and {} with decryption", userId1, userId2);
        Optional<EncryptionKey> encryptionKeyOpt = keyManagementService.getPrivateChatKey(userId1, userId2);
        if (encryptionKeyOpt.isEmpty()) {
            throw new RuntimeException("Encryption key not found for users: " + userId1 + " and " + userId2);
        }

        EncryptionKey encryptionKey = encryptionKeyOpt.get();
        SecretKey secretKey = keyManagementService.getSecretKey(encryptionKey);
        Page<PrivateChatMessage> messages = privateMessageRepository.findPrivateMessagesBetweenUsers(userId1, userId2, pageable);
        
        log.info("Found {} private messages, applying decryption", messages.getContent().size());
        Page<ChatMessageDTO> decrypted = messages.map(m -> convertToDTOWithDecryption(m, secretKey));
    return decrypted;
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

    /**
     * Optimized decryption using an already-fetched active chat SecretKey. Falls back
     * to the message's own key if it differs (e.g. after rotation) or if decryption fails.
     */
    private ChatMessageDTO convertToDTOWithDecryption(PrivateChatMessage message, SecretKey activeKey) {
        String cipher = message.getEncryptedContent();
        String decryptedContent;
        
        if (cipher == null) {
            decryptedContent = null;
        } else if (message.getEncryptionKey() == null) {
            // Legacy or plaintext content
            decryptedContent = cipher;
            log.debug("Message {} has no encryption key; using content as plaintext.", message.getId());
        } else {
            // Check if the content is actually encrypted (valid Base64) or just test data
            if (!isValidBase64(cipher)) {
                // Not valid Base64, treat as plaintext (likely test data)
                decryptedContent = cipher;
                log.debug("Message {} has encryption key but content is not valid Base64; treating as plaintext", message.getId());
            } else {
                try {
                    // Attempt decryption using the active key (the one used when saving the message)
                    decryptedContent = encryptionService.decrypt(cipher, activeKey);
                    log.debug("Successfully decrypted message {} with active key", message.getId());
                } catch (Exception primaryEx) {
                    log.warn("Primary decryption failed for message {}: {}; attempting fallback.", 
                             message.getId(), primaryEx.getMessage());
                    try {
                        // Fallback: use the key attached with the message, covering key rotation scenarios
                        SecretKey fallbackKey = keyManagementService.getSecretKey(message.getEncryptionKey());
                        decryptedContent = encryptionService.decrypt(cipher, fallbackKey);
                        log.debug("Fallback decryption succeeded for message {}.", message.getId());
                    } catch (Exception fallbackEx) {
                        log.error("Fallback decryption failed for message {}: {}", message.getId(), fallbackEx.getMessage());
                        // Last resort: if all decryption fails, treat as plaintext (might be test data)
                        decryptedContent = cipher;
                        log.debug("Final fallback: treating message {} content as plaintext", message.getId());
                    }
                }
            }
        }
        
        return convertToDTO(message, decryptedContent);
    }

    /**
     * Check if a string is valid Base64 format
     */
    private boolean isValidBase64(String str) {
        if (str == null || str.trim().isEmpty()) {
            return false;
        }
        
        try {
            // Check for valid Base64 characters and proper padding
            if (!str.matches("^[A-Za-z0-9+/]*={0,2}$")) {
                return false;
            }
            
            // Try to decode - this will throw if invalid
            java.util.Base64.getDecoder().decode(str);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Convert entity to DTO
     */
    private ChatMessageDTO convertToDTO(PrivateChatMessage message, String content) {
        ChatMessageDTO.ChatMessageDTOBuilder builder = ChatMessageDTO.builder()
                .id(message.getId())
                .senderId(message.getSender().getId())
                .senderName(message.getSender().getUsername()) // Add sender name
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
                .chatId(generateChatId(message.getSender().getId(), message.getRecipient().getId()));
        
        // Add file attachment info if present
        if (message.getFile() != null) {
            FileMetadatum file = message.getFile();
            String category = getFileCategory(file.getContentType());
            String icon = getFileIcon(file.getContentType());
            
            builder.fileId(file.getId())
                   .fileAttachment(ChatMessageDTO.FileAttachment.builder()
                           .fileId(file.getId())
                           .originalName(file.getOriginalFilename())
                           .fileName(file.getStoredFilename())
                           .fileSize(file.getFileSize())
                           .mimeType(file.getContentType())
                           .fileUrl(file.getFileUrl())
                           .category(category)
                           .icon(icon)
                           .uploadedAt(file.getCreatedAt())
                           .uploadedBy(file.getUploadedBy().getId())
                           .build());
        }
        
        return builder.build();
    }

    /**
     * Generate consistent chat ID for private conversations
     */
    private String generateChatId(UUID userId1, UUID userId2) {
        return userId1.compareTo(userId2) < 0 ? userId1 + ":" + userId2 : userId2 + ":" + userId1;
    }
    
    /**
     * Determine file category based on MIME type
     */
    private String getFileCategory(String mimeType) {
        if (mimeType == null) return "file";
        
        if (mimeType.startsWith("image/")) return "image";
        if (mimeType.startsWith("video/")) return "video";
        if (mimeType.startsWith("audio/")) return "audio";
        if (mimeType.equals("application/pdf")) return "pdf";
        if (mimeType.contains("word") || mimeType.contains("document")) return "document";
        if (mimeType.contains("sheet") || mimeType.contains("excel")) return "spreadsheet";
        if (mimeType.contains("presentation") || mimeType.contains("powerpoint")) return "presentation";
        if (mimeType.contains("zip") || mimeType.contains("rar") || mimeType.contains("7z") || 
            mimeType.contains("tar") || mimeType.contains("gz")) return "archive";
        if (mimeType.startsWith("text/")) return "text";
        
        return "file";
    }
    
    /**
     * Get icon for file type
     */
    private String getFileIcon(String mimeType) {
        String category = getFileCategory(mimeType);
        
        return switch (category) {
            case "image" -> "🖼️";
            case "video" -> "🎥";
            case "audio" -> "🎵";
            case "pdf" -> "📕";
            case "document" -> "📄";
            case "spreadsheet" -> "📊";
            case "presentation" -> "📖";
            case "archive" -> "🗜️";
            case "text" -> "📝";
            default -> "📎";
        };
    }
}

