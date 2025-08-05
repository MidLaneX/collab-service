package com.midlinex.collab_service.kafka;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import com.midlinex.collab_service.model.ChatMessage;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaConsumerService {

    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Consume chat messages and broadcast via WebSocket
     */
    @KafkaListener(topics = "${kafka.topics.chat-messages}", groupId = "${spring.kafka.consumer.group-id}")
    public void consumeChatMessage(
            @Payload ChatMessage message,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment
    ) {
        try {
            log.info("Received message from topic: {}, partition: {}, offset: {}, messageId: {}", 
                    topic, partition, offset, message.getId());

            // Broadcast message via WebSocket based on chat type
            broadcastMessage(message);

            // Acknowledge the message
            acknowledgment.acknowledge();
            
        } catch (Exception e) {
            log.error("Error processing chat message from Kafka", e);
            // Don't acknowledge on error - message will be retried
        }
    }

    /**
     * Consume file upload notifications
     */
    @KafkaListener(topics = "${kafka.topics.file-uploads}", groupId = "${spring.kafka.consumer.group-id}")
    public void consumeFileUploadNotification(
            @Payload Object fileNotification,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment
    ) {
        try {
            log.info("Received file upload notification from topic: {}, partition: {}, offset: {}", 
                    topic, partition, offset);

            // Broadcast file upload notification
            messagingTemplate.convertAndSend("/topic/file-uploads", fileNotification);

            // Acknowledge the message
            acknowledgment.acknowledge();
            
        } catch (Exception e) {
            log.error("Error processing file upload notification from Kafka", e);
            // Don't acknowledge on error - message will be retried
        }
    }

    /**
     * Broadcast message via WebSocket based on chat type
     */
    private void broadcastMessage(ChatMessage message) {
        try {
            if (message.getChatType() == ChatMessage.ChatType.PRIVATE) {
                // Send to specific users for private messages
                messagingTemplate.convertAndSendToUser(
                        message.getRecipientId(), 
                        "/queue/messages", 
                        message
                );
                
                // Also send to sender for multi-device sync
                messagingTemplate.convertAndSendToUser(
                        message.getSenderId(), 
                        "/queue/messages", 
                        message
                );
                
            } else if (message.getChatType() == ChatMessage.ChatType.GROUP) {
                // Send to group topic for group messages
                messagingTemplate.convertAndSend(
                        "/topic/group/" + message.getGroupId(), 
                        message
                );
            }
            
            log.debug("Broadcasted message via WebSocket: {}", message.getId());
            
        } catch (Exception e) {
            log.error("Error broadcasting message via WebSocket", e);
            throw e; // Re-throw to prevent acknowledgment
        }
    }

    /**
     * Broadcast typing indicator
     */
    public void broadcastTypingIndicator(String senderId, String chatId, String chatType, boolean isTyping) {
        try {
            TypingIndicator indicator = new TypingIndicator(senderId, chatId, chatType, isTyping);
            
            if ("PRIVATE".equals(chatType)) {
                // Parse recipient ID from chatId (format: "userId1:userId2")
                String[] userIds = chatId.split(":");
                String recipientId = userIds[0].equals(senderId) ? userIds[1] : userIds[0];
                
                messagingTemplate.convertAndSendToUser(
                        recipientId, 
                        "/queue/typing", 
                        indicator
                );
            } else if ("GROUP".equals(chatType)) {
                messagingTemplate.convertAndSend(
                        "/topic/group/" + chatId + "/typing", 
                        indicator
                );
            }
            
        } catch (Exception e) {
            log.error("Error broadcasting typing indicator", e);
        }
    }

    /**
     * Broadcast user status (online/offline)
     */
    public void broadcastUserStatus(String userId, String status) {
        try {
            UserStatus userStatus = new UserStatus(userId, status, System.currentTimeMillis());
            messagingTemplate.convertAndSend("/topic/user-status", userStatus);
            
        } catch (Exception e) {
            log.error("Error broadcasting user status", e);
        }
    }

    /**
     * Broadcast message read receipt
     */
    public void broadcastReadReceipt(String messageId, String userId, String chatId, String chatType) {
        try {
            ReadReceipt receipt = new ReadReceipt(messageId, userId, chatId, chatType, System.currentTimeMillis());
            
            if ("PRIVATE".equals(chatType)) {
                String[] userIds = chatId.split(":");
                String recipientId = userIds[0].equals(userId) ? userIds[1] : userIds[0];
                
                messagingTemplate.convertAndSendToUser(
                        recipientId, 
                        "/queue/receipts", 
                        receipt
                );
            } else if ("GROUP".equals(chatType)) {
                messagingTemplate.convertAndSend(
                        "/topic/group/" + chatId + "/receipts", 
                        receipt
                );
            }
            
        } catch (Exception e) {
            log.error("Error broadcasting read receipt", e);
        }
    }

    // Helper classes for WebSocket messages
    public record TypingIndicator(String senderId, String chatId, String chatType, boolean isTyping) {}
    public record UserStatus(String userId, String status, long timestamp) {}
    public record ReadReceipt(String messageId, String userId, String chatId, String chatType, long timestamp) {}
}
