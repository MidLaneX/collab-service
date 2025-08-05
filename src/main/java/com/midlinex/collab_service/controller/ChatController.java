package com.midlinex.collab_service.controller;

import java.util.List;
import java.util.Optional;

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

import com.midlinex.collab_service.model.ChatMessage;
import com.midlinex.collab_service.service.MessageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*") // Configure appropriately for production
public class ChatController {

    private final MessageService messageService;

    /**
     * Get private messages between two users
     */
    @GetMapping("/private/{userId1}/{userId2}")
    public ResponseEntity<Page<ChatMessage>> getPrivateMessages(
            @PathVariable String userId1,
            @PathVariable String userId2,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        try {
            Pageable pageable = PageRequest.of(page, size);
            Page<ChatMessage> messages = messageService.getPrivateMessages(userId1, userId2, pageable);
            return ResponseEntity.ok(messages);
        } catch (Exception e) {
            log.error("Error getting private messages", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Get group messages
     */
    @GetMapping("/group/{groupId}")
    public ResponseEntity<Page<ChatMessage>> getGroupMessages(
            @PathVariable String groupId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        try {
            Pageable pageable = PageRequest.of(page, size);
            Page<ChatMessage> messages = messageService.getGroupMessages(groupId, pageable);
            return ResponseEntity.ok(messages);
        } catch (Exception e) {
            log.error("Error getting group messages", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Get message by ID
     */
    @GetMapping("/message/{messageId}")
    public ResponseEntity<ChatMessage> getMessage(@PathVariable String messageId) {
        try {
            Optional<ChatMessage> message = messageService.getMessageById(messageId);
            return message.map(ResponseEntity::ok)
                         .orElse(ResponseEntity.notFound().build());
        } catch (Exception e) {
            log.error("Error getting message", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Mark message as read
     */
    @PutMapping("/message/{messageId}/read")
    public ResponseEntity<Void> markAsRead(@PathVariable String messageId) {
        try {
            messageService.markAsRead(messageId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error marking message as read", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Edit message
     */
    @PutMapping("/message/{messageId}")
    public ResponseEntity<ChatMessage> editMessage(
            @PathVariable String messageId,
            @RequestBody EditMessageRequest request
    ) {
        try {
            ChatMessage editedMessage = messageService.editMessage(
                    messageId, request.content(), request.userId());
            return ResponseEntity.ok(editedMessage);
        } catch (Exception e) {
            log.error("Error editing message", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Delete message
     */
    @DeleteMapping("/message/{messageId}")
    public ResponseEntity<Void> deleteMessage(
            @PathVariable String messageId,
            @RequestParam String userId
    ) {
        try {
            messageService.deleteMessage(messageId, userId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error deleting message", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Get unread message count
     */
    @GetMapping("/unread/count/{userId}")
    public ResponseEntity<Long> getUnreadCount(
            @PathVariable String userId,
            @RequestParam(required = false) List<String> groupIds
    ) {
        try {
            Long count = messageService.getUnreadMessageCount(userId, groupIds);
            return ResponseEntity.ok(count);
        } catch (Exception e) {
            log.error("Error getting unread count", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Get unread messages
     */
    @GetMapping("/unread/{userId}")
    public ResponseEntity<List<ChatMessage>> getUnreadMessages(
            @PathVariable String userId,
            @RequestParam(required = false) List<String> groupIds
    ) {
        try {
            List<ChatMessage> messages = messageService.getUnreadMessages(userId, groupIds);
            return ResponseEntity.ok(messages);
        } catch (Exception e) {
            log.error("Error getting unread messages", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    // DTOs
    public record EditMessageRequest(String content, String userId) {}
}
