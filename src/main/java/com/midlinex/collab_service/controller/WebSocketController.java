package com.midlinex.collab_service.controller;

import java.security.Principal;
import java.time.Instant;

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
            // Get user from session or principal
            String userId = getUserIdFromSession(headerAccessor);
            if (userId == null) {
                log.error("User not authenticated");
                return;
            }

            // Set sender information
            chatMessage.setSenderId(userId);
            chatMessage.setCreatedAt(Instant.now());

            // Save message to database with encryption
            ChatMessageDTO savedMessage;
            if (chatMessage.getChatType() == ChatMessageDTO.ChatType.PRIVATE) {
                // Generate chat ID for private messages
                String chatId = generatePrivateChatId(chatMessage.getSenderId(), chatMessage.getRecipientId());
                chatMessage.setChatId(chatId);
                
                savedMessage = privateMessageService.savePrivateMessage(chatMessage);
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
            String userId = getUserIdFromSession(headerAccessor);
            if (userId == null) {
                return;
            }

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
            String userId = getUserIdFromSession(headerAccessor);
            if (userId == null) {
                return;
            }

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
    public void logPrivateMessageSubscription(String userId) {
        log.info("User {} subscribed to private messages", userId);
    }

    /**
     * Handle subscription to group chat
     * Note: Clients will subscribe to /topic/group/{groupId} directly
     */
    public void logGroupMessageSubscription(String userId, String groupId) {
        log.info("User {} subscribed to group {}", userId, groupId);
    }

    /**
     * Handle join group
     * Client sends join request to /app/chat.joinGroup
     */
    @MessageMapping("/chat.joinGroup")
    public void joinGroup(@Payload JoinGroupMessage joinGroup, SimpMessageHeaderAccessor headerAccessor) {
        try {
            String userId = getUserIdFromSession(headerAccessor);
            if (userId == null) {
                return;
            }

            // Create system message for user joining
            ChatMessageDTO systemMessage = ChatMessageDTO.builder()
                    .senderId("SYSTEM")
                    .senderName("System")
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
            String userId = getUserIdFromSession(headerAccessor);
            if (userId == null) {
                return;
            }

            // Create system message for user leaving
            ChatMessageDTO systemMessage = ChatMessageDTO.builder()
                    .senderId("SYSTEM")
                    .senderName("System")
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
    private String getUserIdFromSession(SimpMessageHeaderAccessor headerAccessor) {
        // Try to get from session attributes first
        if (headerAccessor.getSessionAttributes() != null) {
            Object userId = headerAccessor.getSessionAttributes().get("userId");
            if (userId != null) {
                return userId.toString();
            }
        }

        // Try to get from Principal
        Principal user = headerAccessor.getUser();
        if (user != null) {
            return user.getName();
        }

        // For development/testing, try to get from headers
        if (headerAccessor.getSessionAttributes() != null) {
            Object userHeader = headerAccessor.getSessionAttributes().get("user");
            if (userHeader != null) {
                return userHeader.toString();
            }
        }

        return null;
    }

    /**
     * Generate consistent chat ID for private conversations
     */
    private String generatePrivateChatId(String userId1, String userId2) {
        return userId1.compareTo(userId2) < 0 ? userId1 + ":" + userId2 : userId2 + ":" + userId1;
    }

    // Message DTOs for WebSocket communication
    public record TypingMessage(String chatId, String chatType, boolean isTyping) {}
    public record ReadReceiptMessage(String messageId, String chatId, String chatType) {}
    public record ConnectMessage(String userId, String username) {}
    public record JoinGroupMessage(String groupId, String username) {}
    public record LeaveGroupMessage(String groupId, String username) {}
}
