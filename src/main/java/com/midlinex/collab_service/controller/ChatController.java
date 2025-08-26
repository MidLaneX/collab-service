package com.midlinex.collab_service.controller;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.midlinex.collab_service.dto.ChatMessageDTO;
import com.midlinex.collab_service.service.GroupMessageService;
import com.midlinex.collab_service.service.PrivateMessageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*") // Configure appropriately for production
public class ChatController {

    private final PrivateMessageService privateMessageService;
    private final GroupMessageService groupMessageService;

    /**
     * Get private messages between two users
     */
    @GetMapping("/private/{userId1}/{userId2}")
    public ResponseEntity<Page<ChatMessageDTO>> getPrivateMessages(
            @PathVariable UUID userId1,
            @PathVariable UUID userId2,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        try {
     
            Pageable pageable = PageRequest.of(page, size);
            Page<ChatMessageDTO> messages = privateMessageService.getPrivateMessages(userId1, userId2, pageable);
     
            return ResponseEntity.ok(messages);
        } catch (Exception e) {
            log.error("Error getting private messages between {} and {}", userId1, userId2, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Get group messages
     */
    @GetMapping("/group/{groupId}")
    public ResponseEntity<Page<ChatMessageDTO>> getGroupMessages(
            @PathVariable UUID groupId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        try {
            log.info("Getting group messages for group {} (page: {}, size: {})", groupId, page, size);
            
            Pageable pageable = PageRequest.of(page, size);
            Page<ChatMessageDTO> messages = groupMessageService.getGroupMessages(groupId, pageable);
            
            log.info("Successfully retrieved {} group messages (decrypted)", messages.getContent().size());
            
            return ResponseEntity.ok(messages);
        } catch (Exception e) {
            log.error("Error getting group messages for group {}", groupId, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Mark private message as read
     */
    @PutMapping("/private/message/{messageId}/read")
    public ResponseEntity<Void> markPrivateMessageAsRead(@PathVariable UUID messageId) {
        try {
            privateMessageService.markAsRead(messageId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error marking private message as read", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Edit private message
     */
    @PutMapping("/private/message/{messageId}")
    public ResponseEntity<ChatMessageDTO> editPrivateMessage(
            @PathVariable UUID messageId,
            @RequestBody EditMessageRequest request
    ) {
        try {
            ChatMessageDTO editedMessage = privateMessageService.editMessage(
                    messageId, request.content(), UUID.fromString(request.userId()));
            return ResponseEntity.ok(editedMessage);
        } catch (Exception e) {
            log.error("Error editing private message", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Delete private message
     */
    @DeleteMapping("/private/message/{messageId}")
    public ResponseEntity<Void> deletePrivateMessage(
            @PathVariable UUID messageId,
            @RequestParam UUID userId
    ) {
        try {
            privateMessageService.deleteMessage(messageId, userId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error deleting private message", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Edit group message
     */
    @PutMapping("/group/message/{messageId}")
    public ResponseEntity<ChatMessageDTO> editGroupMessage(
            @PathVariable UUID messageId,
            @RequestBody EditMessageRequest request
    ) {
        try {
            ChatMessageDTO editedMessage = groupMessageService.editMessage(
                    messageId, request.content(), UUID.fromString(request.userId()));
            return ResponseEntity.ok(editedMessage);
        } catch (Exception e) {
            log.error("Error editing group message", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Delete group message
     */
    @DeleteMapping("/group/message/{messageId}")
    public ResponseEntity<Void> deleteGroupMessage(
            @PathVariable UUID messageId,
            @RequestParam UUID userId
    ) {
        try {
            groupMessageService.deleteMessage(messageId, userId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error deleting group message", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    // DTOs
    public record EditMessageRequest(String content, String userId) {}
}
