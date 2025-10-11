package com.midlinex.collab_service.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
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
import com.midlinex.collab_service.dto.UserStatusDTO;
import com.midlinex.collab_service.service.UserService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin(origins = "*")
public class UserController {

    private final UserService userService;

    /**
     * Create a new user
     */
    @PostMapping
    public ResponseEntity<UserDTO> createUser(@RequestBody CreateUserRequest request) {
        try {
            UserDTO user = userService.createUser(request.username(), request.email(), request.displayName());
            log.info("User created: {}", user.getId());
            return ResponseEntity.status(HttpStatus.CREATED).body(user);
        } catch (Exception e) {
            log.error("Error creating user", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get chat history between two users
     */
    @GetMapping("/{user1Id}/chats/{user2Id}")
    public ResponseEntity<Page<ChatMessageDTO>> getChatBetweenUsers(
            @PathVariable UUID user1Id,
            @PathVariable UUID user2Id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        try {
            Page<ChatMessageDTO> messages = userService.getChatBetweenUsers(user1Id, user2Id, page, size);
            return ResponseEntity.ok(messages);
        } catch (Exception e) {
            log.error("Error getting chat between users", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get UUID id by user_id (from user-service)
     */
    @GetMapping("/by-user-id/{userId}")
    public ResponseEntity<IdResponse> getIdByUserId(@PathVariable Long userId) {
        try {
            UUID id = userService.getIdByUserId(userId);
            if (id != null) {
                return ResponseEntity.ok(new IdResponse(id));
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            log.error("Error getting id by user_id", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get user by username
     */
    @GetMapping("/username/{username}")
    public ResponseEntity<UserDTO> getUserByUsername(@PathVariable String username) {
        try {
            UserDTO user = userService.getUserByUsername(username);
            if (user != null) {
                return ResponseEntity.ok(user);
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            log.error("Error getting user by username", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get user by ID
     */
    @GetMapping("/{userId:[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}}")
    public ResponseEntity<UserDTO> getUser(@PathVariable UUID userId) {
        try {
            UserDTO user = userService.getUserById(userId);
            if (user != null) {
                return ResponseEntity.ok(user);
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            log.error("Error getting user", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Update user profile
     */
    @PutMapping("/{userId}")
    public ResponseEntity<UserDTO> updateUser(@PathVariable UUID userId, @RequestBody UpdateUserRequest request) {
        try {
            UserDTO updatedUser = userService.updateUser(userId, request.displayName(), request.email());
            return ResponseEntity.ok(updatedUser);
        } catch (Exception e) {
            log.error("Error updating user", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Set user online status
     */
    @PostMapping("/{userId}/status")
    public ResponseEntity<Void> updateUserStatus(@PathVariable UUID userId, @RequestBody UserStatusRequest request) {
        try {
            // Update status in database
            userService.updateUserStatus(userId, request.status());
            
            log.info("User {} status updated to {}", userId, request.status());
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error updating user status", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get all online users
     */
    @GetMapping("/online")
    public ResponseEntity<List<UserStatusDTO>> getOnlineUsers() {
        try {
            List<UserStatusDTO> onlineUsers = userService.getOnlineUsers();
            return ResponseEntity.ok(onlineUsers);
        } catch (Exception e) {
            log.error("Error getting online users", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Search users by username or display name
     */
    @GetMapping("/search")
    public ResponseEntity<List<UserDTO>> searchUsers(@RequestParam String query) {
        try {
            List<UserDTO> users = userService.searchUsers(query);
            return ResponseEntity.ok(users);
        } catch (Exception e) {
            log.error("Error searching users", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get user by email address
     */
    @GetMapping("/email/{email}")
    public ResponseEntity<UserDTO> getUserByEmail(@PathVariable String email) {
        try {
            UserDTO user = userService.getUserByEmail(email);
            if (user != null) {
                return ResponseEntity.ok(user);
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (Exception e) {
            log.error("Error getting user by email", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Add user to group
     */
    @PostMapping("/{userId}/groups/{groupId}")
    public ResponseEntity<Void> addUserToGroup(@PathVariable UUID userId, @PathVariable UUID groupId) {
        try {
            userService.addUserToGroup(userId, groupId);
            
            log.info("User {} added to group {}", userId, groupId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error adding user to group", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Remove user from group
     */
    @DeleteMapping("/{userId}/groups/{groupId}")
    public ResponseEntity<Void> removeUserFromGroup(@PathVariable UUID userId, @PathVariable UUID groupId) {
        try {
            userService.removeUserFromGroup(userId, groupId);
            
            log.info("User {} removed from group {}", userId, groupId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error removing user from group", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get user's groups
     */
    @GetMapping("/{userId}/groups")
    public ResponseEntity<List<UUID>> getUserGroups(@PathVariable UUID userId) {
        try {
            List<UUID> groups = userService.getUserGroups(userId);
            return ResponseEntity.ok(groups);
        } catch (Exception e) {
            log.error("Error getting user groups", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get users with recent messages (paginated)
     * Returns users who have messaged with the current user, ordered by last message time
     */
    @GetMapping("/{userId}/recent-users")
    public ResponseEntity<Page<UserDTO>> getRecentMessagedUsers(
            @PathVariable UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        try {
            Page<UserDTO> users = userService.getRecentMessagedUsers(userId, page, size);
            return ResponseEntity.ok(users);
        } catch (Exception e) {
            log.error("Error getting recent messaged users", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get groups with recent messages (paginated)
     * Returns groups where the user has sent/received messages, ordered by last message time
     */
    @GetMapping("/{userId}/recent-groups")
    public ResponseEntity<Page<GroupDTO>> getRecentMessagedGroups(
            @PathVariable UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        try {
            Page<GroupDTO> groups = userService.getRecentMessagedGroups(userId, page, size);
            return ResponseEntity.ok(groups);
        } catch (Exception e) {
            log.error("Error getting recent messaged groups", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get initial recent users (optimized for first load)
     * Returns first 50 users for faster initial loading
     */
    @GetMapping("/{userId}/recent-users/initial")
    public ResponseEntity<Page<UserDTO>> getInitialRecentUsers(@PathVariable UUID userId) {
        try {
            Page<UserDTO> users = userService.getRecentMessagedUsers(userId, 0, 50);
            return ResponseEntity.ok(users);
        } catch (Exception e) {
            log.error("Error getting initial recent users", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get initial recent groups (optimized for first load)
     * Returns first 50 groups for faster initial loading
     */
    @GetMapping("/{userId}/recent-groups/initial")
    public ResponseEntity<Page<GroupDTO>> getInitialRecentGroups(@PathVariable UUID userId) {
        try {
            Page<GroupDTO> groups = userService.getRecentMessagedGroups(userId, 0, 50);
            return ResponseEntity.ok(groups);
        } catch (Exception e) {
            log.error("Error getting initial recent groups", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Load more recent users for infinite scroll
     * Returns next batch of users with smaller page size for smooth scrolling
     */
    @GetMapping("/{userId}/recent-users/load-more")
    public ResponseEntity<Page<UserDTO>> loadMoreRecentUsers(
            @PathVariable UUID userId,
            @RequestParam int page,
            @RequestParam(defaultValue = "20") int size) {
        try {
            Page<UserDTO> users = userService.getRecentMessagedUsers(userId, page, size);
            return ResponseEntity.ok(users);
        } catch (Exception e) {
            log.error("Error loading more recent users", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Load more recent groups for infinite scroll
     * Returns next batch of groups with smaller page size for smooth scrolling
     */
    @GetMapping("/{userId}/recent-groups/load-more")
    public ResponseEntity<Page<GroupDTO>> loadMoreRecentGroups(
            @PathVariable UUID userId,
            @RequestParam int page,
            @RequestParam(defaultValue = "20") int size) {
        try {
            Page<GroupDTO> groups = userService.getRecentMessagedGroups(userId, page, size);
            return ResponseEntity.ok(groups);
        } catch (Exception e) {
            log.error("Error loading more recent groups", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Delete user account
     */
    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> deleteUser(@PathVariable UUID userId) {
        try {
            userService.deleteUser(userId);
            
            log.info("User {} deleted", userId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Error deleting user", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Get all users (for debugging)
     */
    @GetMapping("/list")
    public ResponseEntity<List<UserDTO>> getAllUsers() {
        try {
            List<UserDTO> users = userService.getAllUsers();
            return ResponseEntity.ok(users);
        } catch (Exception e) {
            log.error("Error getting all users", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }


    // Request DTOs
    public record CreateUserRequest(String username, String email, String displayName) {}
    public record UpdateUserRequest(String displayName, String email) {}
    public record UserStatusRequest(String status) {}
    public record IdResponse(UUID id) {}
}
