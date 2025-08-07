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
import com.midlinex.collab_service.model.Group;
import com.midlinex.collab_service.model.GroupChatMessage;
import com.midlinex.collab_service.model.User;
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
            message.setSenderName(messageDto.getSenderName());
            message.setGroup(group);
            message.setEncryptedContent(encryptedContent);
            message.setType(messageDto.getType().name());
            message.setEncryptionKey(encryptionKey);
            message.setCreatedAt(Instant.now());
            message.setIsEdited(false);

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
    public Page<ChatMessageDTO> getGroupMessages(String groupId, Pageable pageable) {
        Page<GroupChatMessage> messages = groupMessageRepository.findGroupMessages(groupId, pageable);
        
        return messages.map(this::convertToDTOWithDecryption);
    }

    /**
     * Edit a message
     */
    @Transactional
    public ChatMessageDTO editMessage(String messageId, String newContent, String userId) {
        Optional<GroupChatMessage> messageOpt = groupMessageRepository.findById(UUID.fromString(messageId));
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
    public void deleteMessage(String messageId, String userId) {
        Optional<GroupChatMessage> messageOpt = groupMessageRepository.findById(UUID.fromString(messageId));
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
     * Convert entity to DTO with decryption
     */
    private ChatMessageDTO convertToDTOWithDecryption(GroupChatMessage message) {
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
    private ChatMessageDTO convertToDTO(GroupChatMessage message, String content) {
        return ChatMessageDTO.builder()
                .id(message.getId())
                .senderId(message.getSender().getId())
                .senderName(message.getSenderName())
                .groupId(message.getGroup().getId())
                .content(content)
                .encryptedContent(message.getEncryptedContent())
                .type(ChatMessageDTO.MessageType.valueOf(message.getType()))
                .chatType(ChatMessageDTO.ChatType.GROUP)
                .encryptionKeyId(message.getEncryptionKey() != null ? message.getEncryptionKey().getId() : null)
                .createdAt(message.getCreatedAt())
                .isEdited(message.getIsEdited())
                .editedAt(message.getEditedAt())
                .chatId(message.getGroup().getId())
                .build();
    }
}
