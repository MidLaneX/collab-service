package com.midlinex.collab_service.kafka;
import java.util.UUID;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import com.midlinex.collab_service.dto.ChatMessageDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaConsumerService {

    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Consume chat messages and broadcast to WebSocket clients with error handling
     */
    @KafkaListener(topics = "${kafka.topics.chat-messages}", groupId = "${spring.kafka.consumer.group-id}")
    public void consumeChatMessage(
            @Payload ChatMessageDTO message,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment) {
        
        try {
            log.debug("Consuming chat message from Kafka. Topic: {}, Partition: {}, Offset: {}, MessageId: {}", 
                    topic, partition, offset, message != null ? message.getId() : "null");

            // Validate message before processing
            if (message == null) {
                log.warn("Received null chat message from Kafka. Topic: {}, Partition: {}, Offset: {}", topic, partition, offset);
                acknowledgment.acknowledge(); // Acknowledge to skip this message
                return;
            }

            // Broadcast message based on chat type
            if (message.getChatType() == ChatMessageDTO.ChatType.PRIVATE) {
                broadcastPrivateMessage(message);
            } else if (message.getChatType() == ChatMessageDTO.ChatType.GROUP) {
                broadcastGroupMessage(message);
            }

            // Acknowledge message processing
            acknowledgment.acknowledge();
            log.debug("Chat message processed successfully: {}", message.getId());

        } catch (Exception e) {
            log.error("Error processing chat message from Kafka. Topic: {}, Partition: {}, Offset: {}, Error: {}", 
                    topic, partition, offset, e.getMessage(), e);
            // Acknowledge the message to prevent infinite retries of corrupted data
            acknowledgment.acknowledge();
        }
    }

    /**
     * Consume typing indicators and broadcast to relevant clients with error handling
     */
    @KafkaListener(topics = "${kafka.topics.typing-indicators}", groupId = "${spring.kafka.consumer.group-id}")
    public void consumeTypingIndicator(
            @Payload KafkaProducerService.TypingIndicatorMessage typingMessage,
            Acknowledgment acknowledgment) {
        
        try {
            log.debug("Consuming typing indicator: {}", typingMessage);

            // Validate message before processing
            if (typingMessage == null) {
                log.warn("Received null typing indicator message from Kafka");
                acknowledgment.acknowledge();
                return;
            }

            if ("PRIVATE".equals(typingMessage.chatType())) {
                // Send to specific user
                
    String[] userIdStrings = typingMessage.chatId().split(":");
    UUID[] userIds = new UUID[userIdStrings.length];
    for (int i = 0; i < userIdStrings.length; i++) {
        userIds[i] = UUID.fromString(userIdStrings[i]);
    }
    UUID otherUserId = userIds[0].equals(typingMessage.userId()) ? userIds[1] : userIds[0];
    
    messagingTemplate.convertAndSendToUser(
        otherUserId.toString(),
        "/queue/typing",
        typingMessage
    );
            } else if ("GROUP".equals(typingMessage.chatType())) {
                // Send to group topic
                messagingTemplate.convertAndSend(
                    "/topic/group/" + typingMessage.chatId() + "/typing",
                    typingMessage
                );
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("Error processing typing indicator: {}", e.getMessage(), e);
            // Acknowledge to prevent infinite retries
            acknowledgment.acknowledge();
        }
    }

    /**
     * Consume read receipts and broadcast to sender
     */
    @KafkaListener(topics = "${kafka.topics.read-receipts}", groupId = "${spring.kafka.consumer.group-id}")
    public void consumeReadReceipt(
            @Payload KafkaProducerService.ReadReceiptMessage readReceipt,
            Acknowledgment acknowledgment) {
        
        try {
            log.debug("Consuming read receipt: {}", readReceipt);

            if ("PRIVATE".equals(readReceipt.chatType())) {
                // Send read receipt to message sender
                String[] userIdStrings = readReceipt.chatId().split(":");
                UUID[] userIds = new UUID[userIdStrings.length];
                for (int i = 0; i < userIdStrings.length; i++) {
                    userIds[i] = UUID.fromString(userIdStrings[i]);
                }
                UUID otherUserId = userIds[0].equals(readReceipt.userId()) ? userIds[1] : userIds[0];
                
                messagingTemplate.convertAndSendToUser(
                    otherUserId.toString(),
                    "/queue/receipts",
                    readReceipt
                );
            } else if ("GROUP".equals(readReceipt.chatType())) {
                // Send to group topic
                messagingTemplate.convertAndSend(
                    "/topic/group/" + readReceipt.chatId() + "/receipts",
                    readReceipt
                );
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("Error processing read receipt: {}", e.getMessage(), e);
        }
    }

    /**
     * Consume user status updates and broadcast to all connected clients
     */
    @KafkaListener(topics = "${kafka.topics.user-status}", groupId = "${spring.kafka.consumer.group-id}")
    public void consumeUserStatus(
            @Payload KafkaProducerService.UserStatusMessage statusMessage,
            Acknowledgment acknowledgment) {
        
        try {
            log.debug("Consuming user status: {}", statusMessage);

            // Broadcast user status to all connected clients
            messagingTemplate.convertAndSend("/topic/user-status", statusMessage);

            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("Error processing user status: {}", e.getMessage(), e);
        }
    }

    /**
     * Consume file upload notifications
     */
    @KafkaListener(topics = "${kafka.topics.file-uploads}", groupId = "${spring.kafka.consumer.group-id}")
    public void consumeFileUpload(
            @Payload KafkaProducerService.FileUploadMessage fileMessage,
            Acknowledgment acknowledgment) {
        
        try {
            log.debug("Consuming file upload notification: {}", fileMessage);

            // Create file message and broadcast
            ChatMessageDTO fileMessageDto = ChatMessageDTO.builder()
                    .senderId(fileMessage.uploadedBy())
                    .content("File: " + fileMessage.fileName())
                    .type(ChatMessageDTO.MessageType.FILE)
                    .chatType("PRIVATE".equals(fileMessage.chatType()) ? 
                             ChatMessageDTO.ChatType.PRIVATE : ChatMessageDTO.ChatType.GROUP)
                    .recipientId("PRIVATE".equals(fileMessage.chatType()) ? 
                                java.util.UUID.fromString(extractRecipientFromChatId(fileMessage.chatId(), fileMessage.uploadedBy())) : null)
                    .groupId("GROUP".equals(fileMessage.chatType()) ? java.util.UUID.fromString(fileMessage.chatId()) : null)
                    .fileUrl(fileMessage.fileUrl())
                    .fileName(fileMessage.fileName())
                    .chatId(fileMessage.chatId())
                    .build();

            // Broadcast the file message
            if (fileMessageDto.getChatType() == ChatMessageDTO.ChatType.PRIVATE) {
                broadcastPrivateMessage(fileMessageDto);
            } else {
                broadcastGroupMessage(fileMessageDto);
            }

            acknowledgment.acknowledge();

        } catch (Exception e) {
            log.error("Error processing file upload notification: {}", e.getMessage(), e);
        }
    }

    /**
     * Broadcast private message to recipient
     */
    private void broadcastPrivateMessage(ChatMessageDTO message) {
        try {
            // Send to recipient's private queue
            messagingTemplate.convertAndSendToUser(
                message.getRecipientId().toString(),
                "/queue/messages",
                message
            );

            // Also send to sender for multi-device sync
            messagingTemplate.convertAndSendToUser(
                message.getSenderId().toString(),
                "/queue/messages",
                message
            );

            log.debug("Private message broadcasted to users: {} and {}", 
                    message.getSenderId(), message.getRecipientId());

        } catch (Exception e) {
            log.error("Error broadcasting private message: {}", e.getMessage(), e);
        }
    }

    /**
     * Broadcast group message to all group members
     */
    private void broadcastGroupMessage(ChatMessageDTO message) {
        try {
            // Send to group topic - all subscribed group members will receive
            messagingTemplate.convertAndSend(
                "/topic/group/" + message.getGroupId(),
                message
            );

            log.debug("Group message broadcasted to group: {}", message.getGroupId());

        } catch (Exception e) {
            log.error("Error broadcasting group message: {}", e.getMessage(), e);
        }
    }

    /**
     * Utility methods for broadcasting receipts and status updates
     */
    public void broadcastReadReceipt(UUID messageId, UUID userId, String chatId, String chatType) {
        KafkaProducerService.ReadReceiptMessage readReceipt = 
            new KafkaProducerService.ReadReceiptMessage(messageId, chatId, chatType, userId, System.currentTimeMillis());
        
        consumeReadReceipt(readReceipt, () -> {});
    }

    public void broadcastUserStatus(UUID userId, String status) {
        KafkaProducerService.UserStatusMessage statusMessage = 
            new KafkaProducerService.UserStatusMessage(userId, status, System.currentTimeMillis());
        
        consumeUserStatus(statusMessage, () -> {});
    }

    /**
     * Extract recipient ID from private chat ID
     */
    private String extractRecipientFromChatId(String chatId, UUID senderId) {
        String[] userIdStrings = chatId.split(":");
        UUID[] userIds = new UUID[userIdStrings.length];
        for (int i = 0; i < userIdStrings.length; i++) {
            userIds[i] = UUID.fromString(userIdStrings[i]);
        }
        return userIds[0].equals(senderId) ? userIds[1].toString() : userIds[0].toString();
    }
}
