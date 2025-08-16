package com.midlinex.collab_service.controller;

import java.security.Principal;
import java.time.Instant;
import java.util.UUID;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Controller;

import com.midlinex.collab_service.dto.ChatMessageDTO;
import com.midlinex.collab_service.kafka.KafkaProducerService;
import com.midlinex.collab_service.service.GroupMessageService;
import com.midlinex.collab_service.service.PrivateMessageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@Slf4j
public class WebSocketController {

    private final PrivateMessageService privateMessageService;
    private final GroupMessageService groupMessageService;
    private final KafkaProducerService kafkaProducerService;

    /**
     * Handle private and group messages
     * Client sends message via WebSocket to /app/chat.sendMessage
     * Spring's @MessageMapping receives it and processes
     * Kafka Producer sends it to Kafka topic
     * Kafka Consumer broadcasts it to relevant clients
     */
    @MessageMapping("/chat.sendMessage")
    public void sendMessage(@Payload ChatMessageDTO chatMessage, SimpMessageHeaderAccessor headerAccessor) {
        try {
           
            UUID userId = extractUserId(headerAccessor);

            // Set sender information
            chatMessage.setSenderId(userId);
            chatMessage.setCreatedAt(Instant.now());

            // Save message to database with encryption
            ChatMessageDTO savedMessage;
            if (chatMessage.getChatType() == ChatMessageDTO.ChatType.PRIVATE) {
                // Generate chat ID for private messages
                String chatId = generatePrivateChatId(chatMessage.getSenderId(), chatMessage.getRecipientId());
                chatMessage.setChatId(chatId);
                
                try {
                    savedMessage = privateMessageService.savePrivateMessage(chatMessage);
                } catch (Exception e) {
                    log.error("Error saving private message", e);
                    throw new RuntimeException("Failed to save private message", e);
                }

                log.info("Private message saved: {}", savedMessage.getId());
            } else {
                savedMessage = groupMessageService.saveGroupMessage(chatMessage);
                log.info("Group message saved: {}", savedMessage.getId());
            }

            // Send to Kafka for processing and broadcasting
            kafkaProducerService.sendChatMessage(savedMessage);

        } catch (Exception e) {
            log.error("Error sending message", e);
        }
    }

    /**
     * Handle typing indicators
     * Client sends typing status to /app/chat.typing
     */
    @MessageMapping("/chat.typing")
    public void handleTyping(@Payload TypingMessage typingMessage, SimpMessageHeaderAccessor headerAccessor) {
        try {
            UUID userId = extractUserId(headerAccessor);

            // Send typing indicator to Kafka for broadcasting
            kafkaProducerService.sendTypingIndicator(
                    typingMessage.chatId(), 
                    typingMessage.chatType(), 
                    userId, 
                    typingMessage.isTyping()
            );

        } catch (Exception e) {
            log.error("Error handling typing indicator", e);
        }
    }

    /**
     * Handle message read receipts
     * Client sends read receipt to /app/chat.markAsRead
     */
    @MessageMapping("/chat.markAsRead")
    public void markAsRead(@Payload ReadReceiptMessage readReceipt, SimpMessageHeaderAccessor headerAccessor) {
        try {
            UUID userId = extractUserId(headerAccessor);

            // Update message status in database
            if ("PRIVATE".equals(readReceipt.chatType())) {
                privateMessageService.markAsRead(readReceipt.messageId());
            } else {
                // For group messages, we'd need to track read status per user
                // This would require additional implementation
                log.info("Group message read receipt not implemented yet");
            }

            // Broadcast read receipt via Kafka
            kafkaProducerService.sendReadReceipt(
                    readReceipt.messageId(), 
                    readReceipt.chatId(), 
                    readReceipt.chatType(), 
                    userId
            );

        } catch (Exception e) {
            log.error("Error marking message as read", e);
        }
    }

    /**
     * Handle user connection and establish session
     * Client sends connection info to /app/chat.connect
     * This is for WebSocket session management only
     */
    @MessageMapping("/chat.connect")
    public void connectUser(@Payload ConnectMessage connectMessage, SimpMessageHeaderAccessor headerAccessor) {
        try {
            // Store username in session for WebSocket operations
            if (headerAccessor.getSessionAttributes() != null) {
                headerAccessor.getSessionAttributes().put("username", connectMessage.username());
                headerAccessor.getSessionAttributes().put("userId", connectMessage.userId());
            }

            // Broadcast user online status via Kafka (for real-time status updates)
            kafkaProducerService.sendUserStatus(connectMessage.userId(), "online");

            log.info("User {} connected to WebSocket", connectMessage.username());

        } catch (Exception e) {
            log.error("Error connecting user", e);
        }
    }

    /**
     * Handle subscription to private chat messages
     * Note: Clients will subscribe to /user/queue/messages directly
     */
    public void logPrivateMessageSubscription(UUID userId) {
        log.info("User {} subscribed to private messages", userId);
    }

    /**
     * Handle subscription to group chat
     * Note: Clients will subscribe to /topic/group/{groupId} directly
     */
    public void logGroupMessageSubscription(UUID userId, String groupId) {
        log.info("User {} subscribed to group {}", userId, groupId);
    }

    /**
     * Handle join group
     * Client sends join request to /app/chat.joinGroup
     */
    @MessageMapping("/chat.joinGroup")
    public void joinGroup(@Payload JoinGroupMessage joinGroup, SimpMessageHeaderAccessor headerAccessor) {
        try {
            

            // Create system message for user joining
            ChatMessageDTO systemMessage = ChatMessageDTO.builder()
                    .senderId(UUID.fromString("SYSTEM"))
                    .content(joinGroup.username() + " joined the group")
                    .type(ChatMessageDTO.MessageType.SYSTEM)
                    .chatType(ChatMessageDTO.ChatType.GROUP)
                    .groupId(joinGroup.groupId())
                    .createdAt(Instant.now())
                    .build();

            // Send system message to Kafka
            kafkaProducerService.sendChatMessage(systemMessage);

        } catch (Exception e) {
            log.error("Error joining group", e);
        }
    }

    /**
     * Handle leave group
     * Client sends leave request to /app/chat.leaveGroup
     */
    @MessageMapping("/chat.leaveGroup")
    public void leaveGroup(@Payload LeaveGroupMessage leaveGroup, SimpMessageHeaderAccessor headerAccessor) {
        try {

            // Create system message for user leaving
            ChatMessageDTO systemMessage = ChatMessageDTO.builder()
                    .senderId(UUID.fromString("SYSTEM"))
                    .content(leaveGroup.username() + " left the group")
                    .type(ChatMessageDTO.MessageType.SYSTEM)
                    .chatType(ChatMessageDTO.ChatType.GROUP)
                    .groupId(leaveGroup.groupId())
                    .createdAt(Instant.now())
                    .build();

            // Send system message to Kafka
            kafkaProducerService.sendChatMessage(systemMessage);

        } catch (Exception e) {
            log.error("Error leaving group", e);
        }
    }

    /**
     * Handle file upload notifications
     * This is called when a file is uploaded and needs to be broadcast as a message
     */
    public void broadcastFileMessage(ChatMessageDTO fileMessage) {
        try {
            kafkaProducerService.sendChatMessage(fileMessage);
        } catch (Exception e) {
            log.error("Error broadcasting file message", e);
        }
    }

    /**
     * Get user ID from session or Principal
     */
private UUID extractUserId(SimpMessageHeaderAccessor headerAccessor) {
    String userIdStr = null;
    if (headerAccessor.getSessionAttributes() != null) {
        Object userId = headerAccessor.getSessionAttributes().get("userId");
        if (userId != null) {
            userIdStr = userId.toString();
        }
    }
    if (userIdStr == null) {
        Principal user = headerAccessor.getUser();
        if (user != null) {
            userIdStr = user.getName();
        }
    }
    if (userIdStr == null && headerAccessor.getSessionAttributes() != null) {
        Object userHeader = headerAccessor.getSessionAttributes().get("user");
        if (userHeader != null) {
            userIdStr = userHeader.toString();
        }
    }
    if (userIdStr == null) {
        return null;
    }
    try {
        return UUID.fromString(userIdStr);
    } catch (Exception e) {
        log.error("Invalid userId format: {}", userIdStr);
        return null;
    }
}

    /**
     * Generate consistent chat ID for private conversations
     */
    private String generatePrivateChatId(UUID userId1, UUID userId2) {
        return userId1.compareTo(userId2) < 0 ? userId1 + ":" + userId2 : userId2 + ":" + userId1;
    }

    // Message DTOs for WebSocket communication
    public record TypingMessage(String chatId, String chatType, boolean isTyping) {}
    public record ReadReceiptMessage(UUID messageId, String chatId, String chatType) {}
    public record ConnectMessage(UUID userId, String username) {}
    public record JoinGroupMessage(UUID groupId, String username) {}
    public record LeaveGroupMessage(UUID groupId, String username) {}
}
