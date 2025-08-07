package com.midlinex.collab_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.midlinex.collab_service.dto.UserDTO;
import com.midlinex.collab_service.dto.UserStatusDTO;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class UserService {

    private final UserRepository userRepository;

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
}