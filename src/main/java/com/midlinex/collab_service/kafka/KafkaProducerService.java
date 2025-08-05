package com.midlinex.collab_service.kafka;

import java.util.concurrent.CompletableFuture;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import com.midlinex.collab_service.model.ChatMessage;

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

    /**
     * Send chat message to Kafka topic
     */
    public void sendChatMessage(ChatMessage message) {
        try {
            String key = generateMessageKey(message);
            
            CompletableFuture<SendResult<String, Object>> future = 
                kafkaTemplate.send(chatMessagesTopic, key, message);
            
            future.whenComplete((result, exception) -> {
                if (exception == null) {
                    log.debug("Sent message [{}] with offset [{}]", 
                            message.getId(), result.getRecordMetadata().offset());
                } else {
                    log.error("Unable to send message [{}] due to: {}", 
                            message.getId(), exception.getMessage());
                }
            });
            
        } catch (Exception e) {
            log.error("Error sending chat message to Kafka", e);
            throw new RuntimeException("Failed to send message to Kafka", e);
        }
    }

    /**
     * Send file upload notification to Kafka topic
     */
    public void sendFileUploadNotification(Object fileNotification) {
        try {
            CompletableFuture<SendResult<String, Object>> future = 
                kafkaTemplate.send(fileUploadsTopic, fileNotification);
            
            future.whenComplete((result, exception) -> {
                if (exception == null) {
                    log.debug("Sent file upload notification with offset [{}]", 
                            result.getRecordMetadata().offset());
                } else {
                    log.error("Unable to send file upload notification due to: {}", 
                            exception.getMessage());
                }
            });
            
        } catch (Exception e) {
            log.error("Error sending file upload notification to Kafka", e);
            throw new RuntimeException("Failed to send file notification to Kafka", e);
        }
    }

    /**
     * Send message with custom topic and key
     */
    public void sendMessage(String topic, String key, Object message) {
        try {
            CompletableFuture<SendResult<String, Object>> future = 
                kafkaTemplate.send(topic, key, message);
            
            future.whenComplete((result, exception) -> {
                if (exception == null) {
                    log.debug("Sent message to topic [{}] with key [{}] and offset [{}]", 
                            topic, key, result.getRecordMetadata().offset());
                } else {
                    log.error("Unable to send message to topic [{}] with key [{}] due to: {}", 
                            topic, key, exception.getMessage());
                }
            });
            
        } catch (Exception e) {
            log.error("Error sending message to Kafka topic: {}", topic, e);
            throw new RuntimeException("Failed to send message to Kafka", e);
        }
    }

    /**
     * Generate message key for partitioning
     */
    private String generateMessageKey(ChatMessage message) {
        if (message.getChatType() == ChatMessage.ChatType.PRIVATE) {
            // For private messages, use sorted user IDs as key to ensure 
            // messages between same users go to same partition
            String userId1 = message.getSenderId();
            String userId2 = message.getRecipientId();
            return userId1.compareTo(userId2) < 0 ? userId1 + ":" + userId2 : userId2 + ":" + userId1;
        } else if (message.getChatType() == ChatMessage.ChatType.GROUP) {
            // For group messages, use group ID as key
            return message.getGroupId();
        }
        return message.getSenderId(); // fallback
    }
}
