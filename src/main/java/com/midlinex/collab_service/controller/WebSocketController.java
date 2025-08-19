package com.midlinex.collab_service.controller;

import java.util.UUID;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import com.midlinex.collab_service.dto.ChatMessageDTO;
import com.midlinex.collab_service.service.PrivateMessageService;
import com.midlinex.collab_service.service.GroupMessageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@Slf4j
public class WebSocketController {

    private final SimpMessagingTemplate messagingTemplate;
    private final PrivateMessageService privateMessageService;
    private final GroupMessageService groupMessageService;

    @MessageMapping("/chat.connect")
    public void handleConnect(@Payload ConnectRequest request, SimpMessageHeaderAccessor headerAccessor) {
        log.info("User connecting: {} with username: {}", request.userId(), request.username());
        
        // Store user info in session
        if (headerAccessor.getSessionAttributes() != null) {
            headerAccessor.getSessionAttributes().put("userId", request.userId());
            headerAccessor.getSessionAttributes().put("username", request.username());
        }
        
        log.info("User {} connected successfully", request.userId());
    }

    @MessageMapping("/chat.disconnect")
    public void handleDisconnect(@Payload DisconnectRequest request, SimpMessageHeaderAccessor headerAccessor) {
        log.info("User disconnecting: {}", request.userId());
        
        // Clean up session if needed
        if (headerAccessor.getSessionAttributes() != null) {
            headerAccessor.getSessionAttributes().clear();
        }
        
        log.info("User {} disconnected successfully", request.userId());
    }

    @MessageMapping("/chat.sendMessage")
    public void handleMessage(@Payload ChatMessageRequest request, SimpMessageHeaderAccessor headerAccessor) {
        try {
            log.info("Received message: {}", request);
            
            // Get sender ID from session or use the one from request
            String sessionUserId = null;
            if (headerAccessor.getSessionAttributes() != null) {
                sessionUserId = (String) headerAccessor.getSessionAttributes().get("userId");
            }
            
            UUID senderId = sessionUserId != null ? UUID.fromString(sessionUserId) : UUID.fromString(request.senderId());
            
            log.info("Processing message from sender: {}", senderId);
            
            if ("PRIVATE".equals(request.chatType()) && request.recipientId() != null) {
                // Handle private message
                UUID recipientId = UUID.fromString(request.recipientId());
                
                log.info("Sending private message from {} to {}: {}", senderId, recipientId, request.content());
                
                // Create ChatMessageDTO for the service
                ChatMessageDTO messageDto = ChatMessageDTO.builder()
                    .senderId(senderId)
                    .recipientId(recipientId)
                    .content(request.content())
                    .type(ChatMessageDTO.MessageType.valueOf(request.type() != null ? request.type() : "TEXT"))
                    .chatType(ChatMessageDTO.ChatType.PRIVATE)
                    .build();
                
                // Save message to database
                ChatMessageDTO savedMessage = privateMessageService.savePrivateMessage(messageDto);
                
                log.info("Message saved to database: {}", savedMessage);
                
                // Send to recipient via topic-based private channel
                log.info("Sending private message to topic: /topic/private/{}", recipientId);
                messagingTemplate.convertAndSend(
                    "/topic/private/" + recipientId,
                    savedMessage
                );
                log.info("Private message sent to recipient {} via topic", recipientId);
                
                // Also send back to sender for confirmation (optional)
                log.info("Sending confirmation to topic: /topic/private/{}", senderId);
                messagingTemplate.convertAndSend(
                    "/topic/private/" + senderId,
                    savedMessage
                );
                log.info("Message confirmation sent to sender {} via topic", senderId);
                
            } else if ("GROUP".equals(request.chatType()) && request.chatId() != null) {
                // Handle group message
                UUID groupId = UUID.fromString(request.chatId());
                
                log.info("Sending group message from {} to group {}: {}", senderId, groupId, request.content());
                
                // Create ChatMessageDTO for the service
                ChatMessageDTO messageDto = ChatMessageDTO.builder()
                    .senderId(senderId)
                    .groupId(groupId)
                    .content(request.content())
                    .type(ChatMessageDTO.MessageType.valueOf(request.type() != null ? request.type() : "TEXT"))
                    .chatType(ChatMessageDTO.ChatType.GROUP)
                    .build();
                
                // Save message to database
                ChatMessageDTO savedMessage = groupMessageService.saveGroupMessage(messageDto);
                
                log.info("Group message saved to database: {}", savedMessage);
                
                // Send to all group members via WebSocket
                messagingTemplate.convertAndSend("/topic/chat/" + groupId, savedMessage);
                
                log.info("Group message sent to topic /topic/chat/{}", groupId);
            } else {
                log.warn("Invalid message format: {}", request);
            }
            
        } catch (Exception e) {
            log.error("Error handling message: {}", request, e);
        }
    }

    // Request DTOs
    public record ConnectRequest(String userId, String username) {}
    
    public record DisconnectRequest(String userId) {}
    
    public record ChatMessageRequest(
        String senderId,
        String recipientId,
        String content,
        String chatId,
        String chatType,
        String type
    ) {}
}