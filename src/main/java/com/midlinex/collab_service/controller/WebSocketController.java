package com.midlinex.collab_service.controller;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;

import com.midlinex.collab_service.dto.ChatMessageDTO;
import com.midlinex.collab_service.dto.FileMetadataDTO;
import com.midlinex.collab_service.service.GroupMessageService;
import com.midlinex.collab_service.service.PrivateMessageService;
import com.midlinex.collab_service.service.FileService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@Slf4j
public class WebSocketController {

    private final SimpMessagingTemplate messagingTemplate;
    private final PrivateMessageService privateMessageService;
    private final GroupMessageService groupMessageService;
    private final FileService fileService;

    @MessageMapping("/chat.connect")
    public void handleConnect(@Payload ConnectRequest request, SimpMessageHeaderAccessor headerAccessor) {
        log.info("User connecting: {} with username: {}", request.userId(), request.username());
        
        // Store user info in session
        if (headerAccessor.getSessionAttributes() != null) {
            headerAccessor.getSessionAttributes().put("userId", request.userId());
            headerAccessor.getSessionAttributes().put("username", request.username());
            // mark session status as ONLINE
            headerAccessor.getSessionAttributes().put("status", "ONLINE");
        }
        
        log.info("User {} connected successfully", request.userId());
        // Broadcast user ONLINE status
        messagingTemplate.convertAndSend("/topic/status", new StatusUpdate(request.userId(), "ONLINE", null));
    }

    @MessageMapping("/chat.disconnect")
    public void handleDisconnect(@Payload DisconnectRequest request, SimpMessageHeaderAccessor headerAccessor) {
        log.info("User disconnecting: {}", request.userId());
        
        // Prefer userId from session if available
        String sessionUserId = null;
        if (headerAccessor.getSessionAttributes() != null) {
            sessionUserId = (String) headerAccessor.getSessionAttributes().get("userId");
            // mark status in session
            headerAccessor.getSessionAttributes().put("status", "OFFLINE");
        }

        String userId = sessionUserId != null ? sessionUserId : request.userId();

        log.info("User {} disconnected successfully", userId);
        // Broadcast user OFFLINE status with last seen timestamp
        messagingTemplate.convertAndSend("/topic/status", new StatusUpdate(userId, "OFFLINE", Instant.now()));

        // Clean up session after broadcasting
        if (headerAccessor.getSessionAttributes() != null) {
            headerAccessor.getSessionAttributes().clear();
        }
    }

    @MessageMapping("/chat.sendMessage")
    @Transactional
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
                ChatMessageDTO.ChatMessageDTOBuilder messageDtoBuilder = ChatMessageDTO.builder()
                    .senderId(senderId)
                    .recipientId(recipientId)
                    .content(request.content())
                    .type(ChatMessageDTO.MessageType.valueOf(request.type() != null ? request.type() : "TEXT"))
                    .chatType(ChatMessageDTO.ChatType.PRIVATE);
                
                // Add file information if fileId is provided
                if (request.fileId() != null && !request.fileId().trim().isEmpty()) {
                    try {
                        UUID fileId = UUID.fromString(request.fileId());
                        Optional<FileMetadataDTO> fileMetadataOpt = fileService.getFileMetadataForMessage(fileId, senderId);
                        
                        if (fileMetadataOpt.isPresent()) {
                            FileMetadataDTO fileMetadata = fileMetadataOpt.get();
                            messageDtoBuilder
                                .fileUrl(fileMetadata.getFileUrl())
                                .fileName(fileMetadata.getOriginalFilename())
                                .fileSize(fileMetadata.getFileSize())
                                .fileType(fileMetadata.getContentType());
                            
                            log.info("Added file metadata to message: fileId={}, filename={}", fileId, fileMetadata.getOriginalFilename());
                        } else {
                            log.warn("File metadata not found for fileId: {}", fileId);
                        }
                    } catch (Exception e) {
                        log.warn("Failed to get file metadata for fileId {}: {}", request.fileId(), e.getMessage());
                    }
                }
                
                ChatMessageDTO messageDto = messageDtoBuilder.build();
                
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
                
            } else if ("GROUP".equals(request.chatType()) && (request.chatId() != null || request.groupId() != null)) {
                // Handle group message
                UUID groupId = UUID.fromString(request.groupId() != null ? request.groupId() : request.chatId());
                
                log.info("Sending group message from {} to group {}: {}", senderId, groupId, request.content());
                
                // Create ChatMessageDTO for the service
                ChatMessageDTO.ChatMessageDTOBuilder messageDtoBuilder = ChatMessageDTO.builder()
                    .senderId(senderId)
                    .groupId(groupId)
                    .content(request.content())
                    .type(ChatMessageDTO.MessageType.valueOf(request.type() != null ? request.type() : "TEXT"))
                    .chatType(ChatMessageDTO.ChatType.GROUP);
                
                // Add file information if fileId is provided
                if (request.fileId() != null && !request.fileId().trim().isEmpty()) {
                    try {
                        UUID fileId = UUID.fromString(request.fileId());
                        Optional<FileMetadataDTO> fileMetadataOpt = fileService.getFileMetadataForMessage(fileId, senderId);
                        
                        if (fileMetadataOpt.isPresent()) {
                            FileMetadataDTO fileMetadata = fileMetadataOpt.get();
                            messageDtoBuilder
                                .fileUrl(fileMetadata.getFileUrl())
                                .fileName(fileMetadata.getOriginalFilename())
                                .fileSize(fileMetadata.getFileSize())
                                .fileType(fileMetadata.getContentType());
                            
                            log.info("Added file metadata to group message: fileId={}, filename={}", fileId, fileMetadata.getOriginalFilename());
                        } else {
                            log.warn("File metadata not found for fileId: {}", fileId);
                        }
                    } catch (Exception e) {
                        log.warn("Failed to get file metadata for fileId {}: {}", request.fileId(), e.getMessage());
                    }
                }
                
                ChatMessageDTO messageDto = messageDtoBuilder.build();
                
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
        String groupId,
        String chatType,
        String type,
        String fileId
    ) {}
    // User status update payload and event
    public record StatusRequest(String userId, String status) {}
    public record StatusUpdate(String userId, String status, Instant timestamp) {}

    @MessageMapping("/chat.status")
    public void handleStatus(@Payload StatusRequest request) {
        StatusUpdate update = new StatusUpdate(request.userId(), request.status(), Instant.now());
        messagingTemplate.convertAndSend("/topic/status", update);
    }
}