package com.midlinex.collab_service.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.midlinex.collab_service.dto.UserDTO;
import com.midlinex.collab_service.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
@DisplayName("UserController Integration Tests")
public class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserService userService;

    @Autowired
    private ObjectMapper objectMapper;

    private UserDTO testUserDTO;
    private UUID testUserId;

    @BeforeEach
    void setUp() {
        testUserId = UUID.randomUUID();
        testUserDTO = UserDTO.builder()
                .id(testUserId)
                .username("testuser")
                .email("test@example.com")
                .displayName("Test User")
                .status("offline")
                .profilePictureUrl(null)
                .createdAt(Instant.now())
                .lastSeen(Instant.now())
                .isOnline(false)
                .build();
    }

    @Test
    @DisplayName("Should create user successfully with valid request")
    void createUser_WithValidRequest_ShouldReturnCreated() throws Exception {
        // Given
        CreateUserRequest request = new CreateUserRequest(
            "newuser", 
            "newuser@example.com", 
            "New User"
        );
        
        when(userService.createUser(anyString(), anyString(), anyString()))
            .thenReturn(testUserDTO);

        // When & Then
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(testUserId.toString()))
                .andExpect(jsonPath("$.username").value("testuser"))
                .andExpect(jsonPath("$.email").value("test@example.com"));
    }

    @Test
    @DisplayName("Should return internal server error when service throws exception")
    void createUser_WhenServiceThrowsException_ShouldReturnInternalServerError() throws Exception {
        // Given
        CreateUserRequest request = new CreateUserRequest(
            "newuser", 
            "newuser@example.com", 
            "New User"
        );
        
        when(userService.createUser(anyString(), anyString(), anyString()))
            .thenThrow(new RuntimeException("Database error"));

        // When & Then
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isInternalServerError());
    }

    @Test
    @DisplayName("Should return user ID when user exists by user ID")
    void getIdByUserId_WithExistingUser_ShouldReturnId() throws Exception {
        // Given
        Long userId = 123L;
        when(userService.getIdByUserId(userId)).thenReturn(testUserId);

        // When & Then
        mockMvc.perform(get("/api/users/by-user-id/{userId}", userId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(testUserId.toString()));
    }

    @Test
    @DisplayName("Should return not found when user does not exist by user ID")
    void getIdByUserId_WithNonExistingUser_ShouldReturnNotFound() throws Exception {
        // Given
        Long userId = 999L;
        when(userService.getIdByUserId(userId)).thenReturn(null);

        // When & Then
        mockMvc.perform(get("/api/users/by-user-id/{userId}", userId))
                .andExpect(status().isNotFound());
    }

    // Helper record for request body
    record CreateUserRequest(String username, String email, String displayName) {}
}