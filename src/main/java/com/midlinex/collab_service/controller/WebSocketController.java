package com.midlinex.collab_service.controller;

import java.security.Principal;
import java.time.LocalDateTime;

import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.annotation.SubscribeMapping;
import org.springframework.stereotype.Controller;

import com.midlinex.collab_service.kafka.KafkaConsumerService;
import com.midlinex.collab_service.kafka.KafkaProducerService;
import com.midlinex.collab_service.model.ChatMessage;
import com.midlinex.collab_service.service.MessageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@Slf4j
public class WebSocketController {

    private final MessageService messageService;
    private final KafkaProducerService kafkaProducerService;
    private final KafkaConsumerService kafkaConsumerService;

    /**
     * Handle private messages
     */
    @MessageMapping("/chat.sendMessage")
    public void sendMessage(@Payload ChatMessage chatMessage, SimpMessageHeaderAccessor headerAccessor) {
        try {
            // Validate incoming message
            if (chatMessage == null) {
                log.error("Received null chat message");
                return;
            }

            log.debug("Received message: {}", chatMessage);

            // Get user from session
            String userId = getUserIdFromSession(headerAccessor);
            if (userId == null) {
                log.error("User not authenticated");
                return;
            }

            // Validate message content
            if (chatMessage.getContent() == null || chatMessage.getContent().trim().isEmpty()) {
                log.error("Message content is empty");
                return;
            }

            // Set sender information
            chatMessage.setSenderId(userId);
            chatMessage.setCreatedAt(LocalDateTime.now());

            // Save message to database with encryption
            ChatMessage savedMessage;
            if (chatMessage.getChatType() == ChatMessage.ChatType.PRIVATE) {
                savedMessage = messageService.savePrivateMessage(chatMessage);
            } else {
                savedMessage = messageService.saveGroupMessage(chatMessage);
            }

            // Send to Kafka for processing and broadcasting
            kafkaProducerService.sendChatMessage(savedMessage);

            log.info("Message sent successfully: {}", savedMessage.getId());

        } catch (Exception e) {
            log.error("Error sending message: {}", e.getMessage(), e);
        }
    }

    /**
     * Handle typing indicators
     */
    @MessageMapping("/chat.typing")
    public void handleTyping(@Payload TypingMessage typingMessage, SimpMessageHeaderAccessor headerAccessor) {
        try {
            String userId = getUserIdFromSession(headerAccessor);
            if (userId == null) {
                return;
            }

            kafkaConsumerService.broadcastTypingIndicator(
                    userId, 
                    typingMessage.chatId(), 
                    typingMessage.chatType(), 
                    typingMessage.isTyping()
            );

        } catch (Exception e) {
            log.error("Error handling typing indicator", e);
        }
    }

    /**
     * Handle message read receipts
     */
    @MessageMapping("/chat.markAsRead")
    public void markAsRead(@Payload ReadReceiptMessage readReceipt, SimpMessageHeaderAccessor headerAccessor) {
        try {
            String userId = getUserIdFromSession(headerAccessor);
            if (userId == null) {
                return;
            }

            // Update message status in database
            messageService.markAsRead(readReceipt.messageId());

            // Broadcast read receipt
            kafkaConsumerService.broadcastReadReceipt(
                    readReceipt.messageId(), 
                    userId, 
                    readReceipt.chatId(), 
                    readReceipt.chatType()
            );

        } catch (Exception e) {
            log.error("Error marking message as read", e);
        }
    }

    /**
     * Handle user connection
     */
    @MessageMapping("/chat.addUser")
    @SendTo("/topic/user-status")
    public UserStatusMessage addUser(@Payload UserStatusMessage userStatus, SimpMessageHeaderAccessor headerAccessor) {
        try {
            String userId = getUserIdFromSession(headerAccessor);
            if (userId == null) {
                return null;
            }

            // Store username in session (with null check)
            if (headerAccessor.getSessionAttributes() != null) {
                headerAccessor.getSessionAttributes().put("username", userStatus.username());
                headerAccessor.getSessionAttributes().put("userId", userId);
            }

            // Broadcast user online status
            kafkaConsumerService.broadcastUserStatus(userId, "ONLINE");

            return new UserStatusMessage(userStatus.username(), "ONLINE", System.currentTimeMillis());

        } catch (Exception e) {
            log.error("Error adding user", e);
            return null;
        }
    }

    /**
     * Handle subscription to private chat
     */
    @SubscribeMapping("/queue/messages")
    public void subscribeToPrivateMessages(SimpMessageHeaderAccessor headerAccessor) {
        String userId = getUserIdFromSession(headerAccessor);
        log.info("User {} subscribed to private messages", userId);
    }

    /**
     * Handle subscription to group chat
     */
    @SubscribeMapping("/topic/group/{groupId}")
    public void subscribeToGroupMessages(@DestinationVariable String groupId, SimpMessageHeaderAccessor headerAccessor) {
        String userId = getUserIdFromSession(headerAccessor);
        log.info("User {} subscribed to group {}", userId, groupId);
    }

    /**
     * Handle join group
     */
    @MessageMapping("/chat.joinGroup")
    public void joinGroup(@Payload JoinGroupMessage joinGroup, SimpMessageHeaderAccessor headerAccessor) {
        try {
            String userId = getUserIdFromSession(headerAccessor);
            if (userId == null) {
                return;
            }

            // Create system message for user joining
            ChatMessage systemMessage = ChatMessage.builder()
                    .senderId("SYSTEM")
                    .senderName("System")
                    .content(joinGroup.username() + " joined the group")
                    .type(ChatMessage.MessageType.SYSTEM)
                    .chatType(ChatMessage.ChatType.GROUP)
                    .groupId(joinGroup.groupId())
                    .build();

            // Send system message to Kafka
            kafkaProducerService.sendChatMessage(systemMessage);

        } catch (Exception e) {
            log.error("Error joining group", e);
        }
    }

    /**
     * Handle leave group
     */
    @MessageMapping("/chat.leaveGroup")
    public void leaveGroup(@Payload LeaveGroupMessage leaveGroup, SimpMessageHeaderAccessor headerAccessor) {
        try {
            String userId = getUserIdFromSession(headerAccessor);
            if (userId == null) {
                return;
            }

            // Create system message for user leaving
            ChatMessage systemMessage = ChatMessage.builder()
                    .senderId("SYSTEM")
                    .senderName("System")
                    .content(leaveGroup.username() + " left the group")
                    .type(ChatMessage.MessageType.SYSTEM)
                    .chatType(ChatMessage.ChatType.GROUP)
                    .groupId(leaveGroup.groupId())
                    .build();

            // Send system message to Kafka
            kafkaProducerService.sendChatMessage(systemMessage);

        } catch (Exception e) {
            log.error("Error leaving group", e);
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
        Principal principal = headerAccessor.getUser();
        if (principal != null) {
            return principal.getName();
        }

        // Fallback: extract from session ID (for demo purposes)
        String sessionId = headerAccessor.getSessionId();
        return sessionId != null ? "user_" + sessionId.substring(0, 8) : null;
    }

    // Message DTOs
    public record TypingMessage(String chatId, String chatType, boolean isTyping) {}
    public record ReadReceiptMessage(String messageId, String chatId, String chatType) {}
    public record UserStatusMessage(String username, String status, long timestamp) {}
    public record JoinGroupMessage(String groupId, String username) {}
    public record LeaveGroupMessage(String groupId, String username) {}
}
