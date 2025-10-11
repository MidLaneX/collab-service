package com.midlinex.collab_service.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.midlinex.collab_service.dto.ChatMessageDTO;
import com.midlinex.collab_service.dto.GroupDTO;
import com.midlinex.collab_service.dto.UserDTO;
import com.midlinex.collab_service.service.GroupMessageService;
import com.midlinex.collab_service.service.GroupService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/groups")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class GroupController {

    private final GroupService groupService;
    private final GroupMessageService groupMessageService;

    /**
     * Create a new group
     */
    @PostMapping
    public ResponseEntity<GroupDTO> createGroup(@RequestBody CreateGroupRequest request) {
        try {
            GroupDTO group = groupService.createGroup(request.name(), request.description(), request.createdBy());
            log.info("Group created: {}", group.getId());
            return ResponseEntity.status(HttpStatus.CREATED).body(group);
        } catch (Exception e) {
            log.error("Error creating group", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get group by ID
     */
    @GetMapping("/{groupId}")
    public ResponseEntity<GroupDTO> getGroup(@PathVariable UUID groupId) {
        try {
            GroupDTO group = groupService.getGroupById(groupId);
            if (group != null) {
                return ResponseEntity.ok(group);
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            log.error("Error getting group", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Update group information
     */
    @PutMapping("/{groupId}")
    public ResponseEntity<GroupDTO> updateGroup(@PathVariable UUID groupId, @RequestBody UpdateGroupRequest request) {
        try {
            GroupDTO updatedGroup = groupService.updateGroup(groupId, request.name(), request.description());
            return ResponseEntity.ok(updatedGroup);
        } catch (Exception e) {
            log.error("Error updating group", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Delete group
     */
    @DeleteMapping("/{groupId}")
    public ResponseEntity<Void> deleteGroup(@PathVariable UUID groupId) {
        try {
            groupService.deleteGroup(groupId);
            log.info("Group {} deleted", groupId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error deleting group", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Add user to group
     */
    @PostMapping("/{groupId}/members/{userId}")
    public ResponseEntity<Void> addMember(@PathVariable UUID groupId, @PathVariable UUID userId) {
        try {
            groupService.addMember(groupId, userId);
            log.info("User {} added to group {}", userId, groupId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error adding member to group", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Remove user from group
     */
    @DeleteMapping("/{groupId}/members/{userId}")
    public ResponseEntity<Void> removeMember(@PathVariable UUID groupId, @PathVariable UUID userId) {
        try {
            groupService.removeMember(groupId, userId);
            log.info("User {} removed from group {}", userId, groupId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error removing member from group", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get group members
     */
    @GetMapping("/{groupId}/members")
    public ResponseEntity<List<UserDTO>> getGroupMembers(@PathVariable UUID groupId) {
        try {
            List<UserDTO> members = groupService.getGroupMembers(groupId);
            return ResponseEntity.ok(members);
        } catch (Exception e) {
            log.error("Error getting group members", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get user's groups
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<GroupDTO>> getUserGroups(@PathVariable UUID userId) {
        try {
            List<GroupDTO> groups = groupService.getUserGroups(userId);
            return ResponseEntity.ok(groups);
        } catch (Exception e) {
            log.error("Error getting user groups", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Search groups by name
     */
    @GetMapping("/search")
    public ResponseEntity<List<GroupDTO>> searchGroups(@RequestParam String query) {
        try {
            List<GroupDTO> groups = groupService.searchGroups(query);
            return ResponseEntity.ok(groups);
        } catch (Exception e) {
            log.error("Error searching groups", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Send a message to a group
     */
    @PostMapping("/{groupId}/messages")
    public ResponseEntity<ChatMessageDTO> sendGroupMessage(
            @PathVariable UUID groupId,
            @RequestBody SendGroupMessageRequest request
    ) {
        try {
            log.info("Sending message to group {} from user {}", groupId, request.senderId());
            
            // Create ChatMessageDTO
            ChatMessageDTO messageDto = ChatMessageDTO.builder()
                .senderId(request.senderId())
                .groupId(groupId)
                .content(request.content())
                .type(ChatMessageDTO.MessageType.valueOf(request.type() != null ? request.type() : "TEXT"))
                .chatType(ChatMessageDTO.ChatType.GROUP)
                .build();
            
            // Save message to database
            ChatMessageDTO savedMessage = groupMessageService.saveGroupMessage(messageDto);
            
            log.info("Group message saved: {}", savedMessage.getId());
            return ResponseEntity.status(HttpStatus.CREATED).body(savedMessage);
        } catch (Exception e) {
            log.error("Error sending group message", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    // Request DTOs
    public record CreateGroupRequest(String name, String description, UUID createdBy) {}
    public record UpdateGroupRequest(String name, String description) {}
    public record SendGroupMessageRequest(UUID senderId, String content, String type) {}
}
