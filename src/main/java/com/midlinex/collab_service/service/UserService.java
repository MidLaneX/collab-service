package com.midlinex.collab_service.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.midlinex.collab_service.dto.ChatMessageDTO;
import com.midlinex.collab_service.dto.GroupDTO;
import com.midlinex.collab_service.dto.UserDTO;
import com.midlinex.collab_service.dto.UserStatusDTO;
import com.midlinex.collab_service.model.Group;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.GroupChatMessageRepository;
import com.midlinex.collab_service.repository.GroupRepository;
import com.midlinex.collab_service.repository.PrivateChatMessageRepository;
import com.midlinex.collab_service.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final PrivateChatMessageRepository privateChatMessageRepository;
    private final GroupChatMessageRepository groupChatMessageRepository;

    /**
     * Create a new user
     */
    public UserDTO createUser(String username, String email, String displayName) {
        // Check if username already exists
        if (userRepository.findByUsername(username).isPresent()) {
            throw new RuntimeException("Username already exists");
        }

        // Check if email already exists
        if (userRepository.findByEmail(email).isPresent()) {
            throw new RuntimeException("Email already exists");
        }

        User user = new User();
        user.setId(UUID.randomUUID().toString());
        user.setUsername(username);
        user.setEmail(email);
        user.setStatus("offline");  // Use lowercase to match database constraint
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        user.setLastActiveAt(Instant.now());
        // Note: displayName is not stored in database, using username as displayName in DTO

        User savedUser = userRepository.save(user);
        log.info("Created new user: {}", savedUser.getUsername());

        return convertToDTO(savedUser);
    }

    /**
     * Get user by ID
     */
    @Transactional(readOnly = true)
    public UserDTO getUserById(String userId) {
        return userRepository.findById(userId)
                .map(this::convertToDTO)
                .orElse(null);
    }

    /**
     * Get user by username
     */
    @Transactional(readOnly = true)
    public UserDTO getUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .map(this::convertToDTO)
                .orElse(null);
    }

    /**
     * Update user profile
     */
    public UserDTO updateUser(String userId, String displayName, String email) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (email != null && !email.equals(user.getEmail())) {
            // Check if new email is already taken
            if (userRepository.findByEmail(email).isPresent()) {
                throw new RuntimeException("Email already exists");
            }
            user.setEmail(email);
        }

        user.setUpdatedAt(Instant.now());
        User updatedUser = userRepository.save(user);
        return convertToDTO(updatedUser);
    }

    /**
     * Update user status (online/offline)
     */
    public void updateUserStatus(String userId, String status) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Convert status to lowercase to match database constraint
        String normalizedStatus = status.toLowerCase();
        user.setStatus(normalizedStatus);
        user.setLastActiveAt(Instant.now());
        user.setUpdatedAt(Instant.now());

        userRepository.save(user);
        log.info("Updated user {} status to {}", userId, normalizedStatus);
    }

    /**
     * Get all online users
     */
    @Transactional(readOnly = true)
    public List<UserStatusDTO> getOnlineUsers() {
        return userRepository.findByStatus("online")  // Use lowercase to match database values
                .stream()
                .map(this::convertToStatusDTO)
                .collect(Collectors.toList());
    }

    /**
     * Search users by username or email
     */
    @Transactional(readOnly = true)
    public List<UserDTO> searchUsers(String query) {
        return userRepository.findByUsernameContainingIgnoreCaseOrEmailContainingIgnoreCase(query, query)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Add user to group
     */
    public void addUserToGroup(String userId, String groupId) {
        userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Note: This would require a UserGroup entity or updating the Group entity
        // For now, we'll just log the action
        log.info("Adding user {} to group {}", userId, groupId);
        // Implementation depends on your group membership model
    }

    /**
     * Remove user from group
     */
    public void removeUserFromGroup(String userId, String groupId) {
        log.info("Removing user {} from group {}", userId, groupId);
        // Implementation depends on your group membership model
    }

    /**
     * Get user's groups
     */
    @Transactional(readOnly = true)
    public List<String> getUserGroups(String userId) {
        // This would require a UserGroup entity or group membership tracking
        // For now, return empty list
        log.info("Getting groups for user {}", userId);
        return List.of();
    }

    /**
     * Delete user account
     */
    public void deleteUser(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        userRepository.delete(user);
        log.info("Deleted user: {}", userId);
    }

    /**
     * Get users with recent messages (paginated)
     * Returns users who have messaged with the current user, ordered by last message time
     */
    @Transactional(readOnly = true)
    public Page<UserDTO> getRecentMessagedUsers(String userId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        
        // Get distinct users who have had private conversations with this user
        // This query gets users ordered by their most recent message timestamp
        List<User> recentUsers = userRepository.findUsersWithRecentMessages(userId, pageable);
        
        List<UserDTO> userDTOs = recentUsers.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
        
        // Get total count for pagination
        long total = userRepository.countUsersWithMessages(userId);
        
        return new PageImpl<>(userDTOs, pageable, total);
    }

    /**
     * Get groups with recent messages (paginated)
     * Returns groups where the user has sent/received messages, ordered by last message time
     */
    @Transactional(readOnly = true)
    public Page<GroupDTO> getRecentMessagedGroups(String userId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        
        // Get distinct groups where this user has participated in conversations
        List<Group> recentGroups = groupRepository.findGroupsWithRecentMessages(userId, pageable);
        
        List<GroupDTO> groupDTOs = recentGroups.stream()
                .map(this::convertGroupToDTO)
                .collect(Collectors.toList());
        
        // Get total count for pagination
        long total = groupRepository.countGroupsWithMessages(userId);
        
        return new PageImpl<>(groupDTOs, pageable, total);
    }

    /**
     * Get chat history between two users (paginated)
     */
    @Transactional(readOnly = true)
    public Page<ChatMessageDTO> getChatBetweenUsers(String user1Id, String user2Id, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<com.midlinex.collab_service.model.PrivateChatMessage> messagePage = privateChatMessageRepository.findPrivateMessagesBetweenUsers(user1Id, user2Id, pageable);
        List<ChatMessageDTO> dtos = messagePage.getContent().stream().map(this::convertToChatMessageDTO).toList();
        return new PageImpl<>(dtos, pageable, messagePage.getTotalElements());
    }

    /**
     * Convert User entity to UserDTO
     */
    private UserDTO convertToDTO(User user) {
        return UserDTO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .displayName(user.getUsername()) // Use username as display name since no separate field
                .status(user.getStatus())
                .createdAt(user.getCreatedAt())
                .lastSeen(user.getLastActiveAt())
                .isOnline("online".equals(user.getStatus()))  // Check lowercase value
                .build();
    }

    /**
     * Convert User entity to UserStatusDTO
     */
    private UserStatusDTO convertToStatusDTO(User user) {
        return UserStatusDTO.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .displayName(user.getUsername()) // Use username as display name
                .status(user.getStatus())
                .lastSeen(user.getLastActiveAt())
                .isOnline("online".equals(user.getStatus()))  // Check lowercase value
                .build();
    }

    /**
     * Convert Group entity to GroupDTO
     */
    private GroupDTO convertGroupToDTO(Group group) {
        return GroupDTO.builder()
                .id(group.getId())
                .name(group.getName())
                .description(group.getDescription())
                .createdBy(group.getCreatedBy().getId())
                .createdAt(group.getCreatedAt())
                .updatedAt(group.getUpdatedAt())
                .memberIds(List.of()) // Would be populated from UserGroup entity
                .memberCount(0) // Would be calculated from UserGroup entity
                .build();
    }

    /**
     * Convert PrivateChatMessage entity to ChatMessageDTO
     */
    private ChatMessageDTO convertToChatMessageDTO(com.midlinex.collab_service.model.PrivateChatMessage msg) {
        return ChatMessageDTO.builder()
                .id(msg.getId())
                .senderId(msg.getSender().getId())
                .senderName(msg.getSenderName())
                .recipientId(msg.getRecipient().getId())
                .content(msg.getEncryptedContent())
                .type(ChatMessageDTO.MessageType.valueOf(msg.getType()))
                .createdAt(msg.getCreatedAt())
                .deliveredAt(msg.getDeliveredAt())
                .readAt(msg.getReadAt())
                .isEdited(msg.getIsEdited() != null ? msg.getIsEdited() : false)
                .editedAt(msg.getEditedAt())
                .build();
    }
}