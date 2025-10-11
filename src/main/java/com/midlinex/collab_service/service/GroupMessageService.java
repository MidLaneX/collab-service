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
import com.midlinex.collab_service.model.Group;
import com.midlinex.collab_service.model.GroupChatMessage;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.FileMetadataRepository;
import com.midlinex.collab_service.repository.GroupChatMessageRepository;
import com.midlinex.collab_service.repository.GroupRepository;
import com.midlinex.collab_service.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class GroupMessageService {

    private final GroupChatMessageRepository groupMessageRepository;
    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final FileMetadataRepository fileMetadataRepository;
    private final KeyManagementService keyManagementService;
    private final EncryptionService encryptionService;


    /**
     * Save a group message with encryption
     */
    @Transactional
    public ChatMessageDTO saveGroupMessage(ChatMessageDTO messageDto) {
        try {
            // Get users and group
            Optional<User> senderOpt = userRepository.findById(messageDto.getSenderId());
            Optional<Group> groupOpt = groupRepository.findById(messageDto.getGroupId());

            if (senderOpt.isEmpty()) {
                throw new RuntimeException("Sender not found");
            }

            if (groupOpt.isEmpty()) {
                throw new RuntimeException("Group not found");
            }

            User sender = senderOpt.get();
            Group group = groupOpt.get();

            // Get or create encryption key for group chat
            EncryptionKey encryptionKey = keyManagementService.getOrCreateGroupChatKey(
                    messageDto.getGroupId(), messageDto.getRecipientIds(), messageDto.getSenderId());

            // Encrypt the message content
            SecretKey secretKey = keyManagementService.getSecretKey(encryptionKey);
            String encryptedContent = encryptionService.encrypt(messageDto.getContent(), secretKey);

            // Create and save the message entity
            GroupChatMessage message = new GroupChatMessage();
            message.setSender(sender);
            message.setGroup(group);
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
                    log.info("Linked file {} to group message", messageDto.getFileId());
                } else {
                    log.warn("File {} not found for group message", messageDto.getFileId());
                }
            }

            GroupChatMessage savedMessage = groupMessageRepository.save(message);

            // Convert back to DTO
            return convertToDTO(savedMessage, messageDto.getContent()); // Pass original content for response

        } catch (Exception e) {
            log.error("Error saving group message", e);
            throw new RuntimeException("Failed to save group message", e);
        }
    }

    /**
     * Get group messages with decryption
     */
    public Page<ChatMessageDTO> getGroupMessages(UUID groupId, Pageable pageable) {
        log.info("Getting group messages for group {} with decryption", groupId);
        
        // Get the group encryption key once for optimization
        Optional<EncryptionKey> encryptionKeyOpt = keyManagementService.getGroupChatKey(groupId);
        SecretKey secretKey = null;
        
        if (encryptionKeyOpt.isPresent()) {
            try {
                EncryptionKey encryptionKey = encryptionKeyOpt.get();
                log.debug("Found encryption key for group {}: keyId={}, chatType={}, chatIdentifier={}", 
                         groupId, encryptionKey.getId(), encryptionKey.getChatType(), encryptionKey.getChatIdentifier());
                secretKey = keyManagementService.getSecretKey(encryptionKey);
                log.debug("Successfully obtained secret key for group {}", groupId);
            } catch (Exception e) {
                log.warn("Failed to get secret key for group {}: {}", groupId, e.getMessage());
                log.debug("Full exception details:", e);
            }
        } else {
            log.warn("No encryption key found for group {}", groupId);
        }
        
        Page<GroupChatMessage> messages = groupMessageRepository.findGroupMessages(groupId, pageable);
        log.info("Found {} group messages, applying decryption", messages.getContent().size());
        
        // Use optimized decryption with the pre-fetched key
        final SecretKey finalSecretKey = secretKey;
        Page<ChatMessageDTO> decrypted = messages.map(message -> convertToDTOWithOptimizedDecryption(message, finalSecretKey));
        
        return decrypted;
    }

    /**
     * Edit a message
     */
    @Transactional
    public ChatMessageDTO editMessage(UUID messageId, String newContent, UUID userId) {
        Optional<GroupChatMessage> messageOpt = groupMessageRepository.findById(messageId);
        if (messageOpt.isEmpty()) {
            throw new RuntimeException("Message not found: " + messageId);
        }

        GroupChatMessage message = messageOpt.get();
        
        // Check if user is authorized to edit
        if (!message.getSender().getId().equals(userId)) {
            throw new RuntimeException("Unauthorized to edit message");
        }

        try {
            // Get encryption key
            Optional<EncryptionKey> keyOpt = keyManagementService.getGroupChatKey(message.getGroup().getId());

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

            GroupChatMessage savedMessage = groupMessageRepository.save(message);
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
        Optional<GroupChatMessage> messageOpt = groupMessageRepository.findById(messageId);
        if (messageOpt.isEmpty()) {
            throw new RuntimeException("Message not found: " + messageId);
        }

        GroupChatMessage message = messageOpt.get();
        
        // Check if user is authorized to delete
        if (!message.getSender().getId().equals(userId)) {
            throw new RuntimeException("Unauthorized to delete message");
        }

        groupMessageRepository.delete(message);
    }

    /**
     * Convert entity to DTO with optimized decryption using pre-fetched group key
     */
    private ChatMessageDTO convertToDTOWithOptimizedDecryption(GroupChatMessage message, SecretKey groupKey) {
        String cipher = message.getEncryptedContent();
        String decryptedContent;
        
        if (cipher == null) {
            // No encrypted content, possibly legacy or plain text
            decryptedContent = null;
            log.debug("Message {} has no encrypted content", message.getId());
        } else if (message.getEncryptionKey() == null) {
            // Legacy or plaintext content - treat as unencrypted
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
                    // First try with the pre-fetched group key for optimization
                    if (groupKey != null) {
                        decryptedContent = encryptionService.decrypt(cipher, groupKey);
                        log.debug("Successfully decrypted group message {} with pre-fetched key", message.getId());
                    } else {
                        // No group key available, get the key from the message
                        SecretKey messageKey = keyManagementService.getSecretKey(message.getEncryptionKey());
                        decryptedContent = encryptionService.decrypt(cipher, messageKey);
                        log.debug("Successfully decrypted group message {} with message-specific key", message.getId());
                    }
                } catch (Exception primaryEx) {
                    log.warn("Primary decryption failed for group message {}: {}; attempting fallback.", 
                             message.getId(), primaryEx.getMessage());
                    try {
                        // Fallback: try to get the key from the message if we used group key initially
                        if (groupKey != null) {
                            SecretKey fallbackKey = keyManagementService.getSecretKey(message.getEncryptionKey());
                            decryptedContent = encryptionService.decrypt(cipher, fallbackKey);
                            log.debug("Fallback decryption succeeded for group message {}.", message.getId());
                        } else {
                            // If we already tried with message key, treat as plaintext
                            decryptedContent = cipher;
                            log.debug("Fallback: treating message {} content as plaintext", message.getId());
                        }
                    } catch (Exception fallbackEx) {
                        log.error("Fallback decryption failed for group message {}: {}", message.getId(), fallbackEx.getMessage());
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
    private ChatMessageDTO convertToDTO(GroupChatMessage message, String content) {
        ChatMessageDTO.ChatMessageDTOBuilder builder = ChatMessageDTO.builder()
                .id(message.getId())
                .senderId(message.getSender().getId())
                .senderName(message.getSender().getUsername()) // Add sender name
                .groupId(message.getGroup().getId())
                .content(content)
                .encryptedContent(message.getEncryptedContent())
                .type(ChatMessageDTO.MessageType.valueOf(message.getType()))
                .chatType(ChatMessageDTO.ChatType.GROUP)
                .encryptionKeyId(message.getEncryptionKey() != null ? message.getEncryptionKey().getId() : null)
                .createdAt(message.getCreatedAt())
                .isEdited(message.getIsEdited())
                .editedAt(message.getEditedAt())
                .chatId(message.getGroup().getId().toString());
        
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

