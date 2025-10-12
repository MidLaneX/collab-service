package com.midlinex.collab_service.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("User Model Unit Tests")
public class UserTest {

    private User user;
    private UUID testId;
    private Instant testTime;

    @BeforeEach
    void setUp() {
        user = new User();
        testId = UUID.randomUUID();
        testTime = Instant.now();
    }

    @Test
    @DisplayName("Should create user with all fields")
    void createUser_WithAllFields_ShouldSetFieldsCorrectly() {
        // Given
        String username = "testuser";
        String email = "test@example.com";
        String publicKey = "test-public-key";
        Long userId = 123L;
        String profilePictureUrl = "https://example.com/profile.jpg";
        String status = "online";

        // When
        user.setId(testId);
        user.setUsername(username);
        user.setEmail(email);
        user.setPublicKey(publicKey);
        user.setUserId(userId);
        user.setProfilePictureUrl(profilePictureUrl);
        user.setStatus(status);
        user.setCreatedAt(testTime);
        user.setUpdatedAt(testTime);
        user.setLastActiveAt(testTime);

        // Then
        assertEquals(testId, user.getId());
        assertEquals(username, user.getUsername());
        assertEquals(email, user.getEmail());
        assertEquals(publicKey, user.getPublicKey());
        assertEquals(userId, user.getUserId());
        assertEquals(profilePictureUrl, user.getProfilePictureUrl());
        assertEquals(status, user.getStatus());
        assertEquals(testTime, user.getCreatedAt());
        assertEquals(testTime, user.getUpdatedAt());
        assertEquals(testTime, user.getLastActiveAt());
    }

    @Test
    @DisplayName("Should create user with minimal required fields")
    void createUser_WithMinimalFields_ShouldSetRequiredFields() {
        // Given
        String username = "testuser";

        // When
        user.setId(testId);
        user.setUsername(username);

        // Then
        assertEquals(testId, user.getId());
        assertEquals(username, user.getUsername());
        assertNull(user.getEmail());
        assertNull(user.getPublicKey());
        assertNull(user.getUserId());
        assertNull(user.getProfilePictureUrl());
        assertNull(user.getStatus());
        assertNull(user.getCreatedAt());
        assertNull(user.getUpdatedAt());
        assertNull(user.getLastActiveAt());
    }

    @Test
    @DisplayName("Should handle null values gracefully")
    void user_WithNullValues_ShouldHandleGracefully() {
        // When
        user.setId(null);
        user.setUsername(null);
        user.setEmail(null);
        user.setPublicKey(null);
        user.setUserId(null);
        user.setProfilePictureUrl(null);
        user.setStatus(null);
        user.setCreatedAt(null);
        user.setUpdatedAt(null);
        user.setLastActiveAt(null);

        // Then
        assertNull(user.getId());
        assertNull(user.getUsername());
        assertNull(user.getEmail());
        assertNull(user.getPublicKey());
        assertNull(user.getUserId());
        assertNull(user.getProfilePictureUrl());
        assertNull(user.getStatus());
        assertNull(user.getCreatedAt());
        assertNull(user.getUpdatedAt());
        assertNull(user.getLastActiveAt());
    }

    @Test
    @DisplayName("Should update timestamp fields independently")
    void user_UpdateTimestamps_ShouldUpdateIndependently() {
        // Given
        Instant createdTime = Instant.now().minusSeconds(3600);
        Instant updatedTime = Instant.now().minusSeconds(1800);
        Instant lastActiveTime = Instant.now();

        // When
        user.setCreatedAt(createdTime);
        user.setUpdatedAt(updatedTime);
        user.setLastActiveAt(lastActiveTime);

        // Then
        assertEquals(createdTime, user.getCreatedAt());
        assertEquals(updatedTime, user.getUpdatedAt());
        assertEquals(lastActiveTime, user.getLastActiveAt());
        assertNotEquals(user.getCreatedAt(), user.getUpdatedAt());
        assertNotEquals(user.getUpdatedAt(), user.getLastActiveAt());
    }

    @Test
    @DisplayName("Should set and get user status correctly")
    void user_SetStatus_ShouldUpdateCorrectly() {
        // Given
        String[] statuses = {"online", "offline", "away", "busy"};

        for (String status : statuses) {
            // When
            user.setStatus(status);

            // Then
            assertEquals(status, user.getStatus());
        }
    }
}