package com.midlinex.collab_service.kafka;

import java.util.concurrent.CompletableFuture;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import com.midlinex.collab_service.dto.ChatMessageDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaProducerService {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${kafka.topics.chat-messages}")
    private String chatMessagesTopic;

    @Value("${kafka.topics.file-uploads}")
    private String fileUploadsTopic;

    @Value("${kafka.topics.typing-indicators}")
    private String typingIndicatorsTopic;

    @Value("${kafka.topics.read-receipts}")
    private String readReceiptsTopic;

    @Value("${kafka.topics.user-status}")
    private String userStatusTopic;

    /**
     * Send chat message to Kafka topic for processing and broadcasting
     */
    public void sendChatMessage(ChatMessageDTO message) {
        try {
            String key = generateMessageKey(message);
            CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(chatMessagesTopic, key, message);
            
            future.whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Failed to send chat message to Kafka: {}", ex.getMessage(), ex);
                } else {
                    log.debug("Chat message sent to Kafka successfully. Topic: {}, Partition: {}, Offset: {}", 
                            result.getRecordMetadata().topic(),
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset());
                }
            });
        } catch (Exception e) {
            log.error("Error sending chat message to Kafka", e);
        }
    }

    /**
     * Send typing indicator to Kafka
     */
    public void sendTypingIndicator(String chatId, String chatType, String userId, boolean isTyping) {
        try {
            TypingIndicatorMessage typingMessage = new TypingIndicatorMessage(
                    chatId, chatType, userId, isTyping, System.currentTimeMillis()
            );
            
            String key = chatId;
            CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(typingIndicatorsTopic, key, typingMessage);
            
            future.whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Failed to send typing indicator to Kafka: {}", ex.getMessage(), ex);
                } else {
                    log.debug("Typing indicator sent to Kafka successfully for chat: {}", chatId);
                }
            });
        } catch (Exception e) {
            log.error("Error sending typing indicator to Kafka", e);
        }
    }

    /**
     * Send read receipt to Kafka
     */
    public void sendReadReceipt(String messageId, String chatId, String chatType, String userId) {
        try {
            ReadReceiptMessage readReceipt = new ReadReceiptMessage(
                    messageId, chatId, chatType, userId, System.currentTimeMillis()
            );
            
            String key = messageId;
            CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(readReceiptsTopic, key, readReceipt);
            
            future.whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Failed to send read receipt to Kafka: {}", ex.getMessage(), ex);
                } else {
                    log.debug("Read receipt sent to Kafka successfully for message: {}", messageId);
                }
            });
        } catch (Exception e) {
            log.error("Error sending read receipt to Kafka", e);
        }
    }

    /**
     * Send user status update to Kafka
     */
    public void sendUserStatus(String userId, String status) {
        try {
            UserStatusMessage statusMessage = new UserStatusMessage(
                    userId, status, System.currentTimeMillis()
            );
            
            String key = userId;
            CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(userStatusTopic, key, statusMessage);
            
            future.whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Failed to send user status to Kafka: {}", ex.getMessage(), ex);
                } else {
                    log.debug("User status sent to Kafka successfully for user: {}", userId);
                }
            });
        } catch (Exception e) {
            log.error("Error sending user status to Kafka", e);
        }
    }

    /**
     * Send file upload notification to Kafka
     */
    public void sendFileUploadNotification(String fileId, String uploadedBy, String chatId, String chatType, String fileName, String fileUrl) {
        try {
            FileUploadMessage fileMessage = new FileUploadMessage(
                    fileId, uploadedBy, chatId, chatType, fileName, fileUrl, System.currentTimeMillis()
            );
            
            String key = fileId;
            CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(fileUploadsTopic, key, fileMessage);
            
            future.whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Failed to send file upload notification to Kafka: {}", ex.getMessage(), ex);
                } else {
                    log.debug("File upload notification sent to Kafka successfully for file: {}", fileId);
                }
            });
        } catch (Exception e) {
            log.error("Error sending file upload notification to Kafka", e);
        }
    }

    /**
     * Generate message key for partitioning
     */
    private String generateMessageKey(ChatMessageDTO message) {
        if (message.getChatType() == ChatMessageDTO.ChatType.PRIVATE) {
            // For private messages, use consistent ordering between two users
            String userId1 = message.getSenderId();
            String userId2 = message.getRecipientId();
            return userId1.compareTo(userId2) < 0 ? userId1 + ":" + userId2 : userId2 + ":" + userId1;
        } else {
            // For group messages, use group ID
            return message.getGroupId();
        }
    }

    // Message DTOs for Kafka
    public record TypingIndicatorMessage(
            String chatId,
            String chatType,
            String userId,
            boolean isTyping,
            long timestamp
    ) {}

    public record ReadReceiptMessage(
            String messageId,
            String chatId,
            String chatType,
            String userId,
            long timestamp
    ) {}

    public record UserStatusMessage(
            String userId,
            String status,
            long timestamp
    ) {}

    public record FileUploadMessage(
            String fileId,
            String uploadedBy,
            String chatId,
            String chatType,
            String fileName,
            String fileUrl,
            long timestamp
    ) {}
}
