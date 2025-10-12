package com.midlinex.collab_service.service;

import com.midlinex.collab_service.dto.UserDTO;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.GroupRepository;
import com.midlinex.collab_service.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService Unit Tests")
public class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private GroupRepository groupRepository;

    @Mock
    private PrivateMessageService privateMessageService;

    @InjectMocks
    private UserService userService;

    private User testUser;
    private UUID testUserId;

    @BeforeEach
    void setUp() {
        testUserId = UUID.randomUUID();
        testUser = createTestUser();
    }

    private User createTestUser() {
        User user = new User();
        user.setId(testUserId);
        user.setUsername("testuser");
        user.setEmail("test@example.com");
        user.setStatus("offline");
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        user.setLastActiveAt(Instant.now());
        return user;
    }

    @Test
    @DisplayName("Should create user successfully with valid data")
    void createUser_WithValidData_ShouldReturnUserDTO() {
        // Given
        String username = "newuser";
        String email = "newuser@example.com";
        String displayName = "New User";

        when(userRepository.findByUsername(username)).thenReturn(Optional.empty());
        when(userRepository.findByEmail(email)).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenReturn(testUser);

        // When
        UserDTO result = userService.createUser(username, email, displayName);

        // Then
        assertNotNull(result);
        assertEquals(testUser.getId(), result.getId());
        assertEquals(testUser.getUsername(), result.getUsername());
        assertEquals(testUser.getEmail(), result.getEmail());
        
        verify(userRepository).findByUsername(username);
        verify(userRepository).findByEmail(email);
        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw exception when username already exists")
    void createUser_WithExistingUsername_ShouldThrowException() {
        // Given
        String username = "existinguser";
        String email = "test@example.com";
        String displayName = "Test User";

        when(userRepository.findByUsername(username)).thenReturn(Optional.of(testUser));

        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, 
            () -> userService.createUser(username, email, displayName));

        assertEquals("Username already exists", exception.getMessage());
        verify(userRepository).findByUsername(username);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw exception when email already exists")
    void createUser_WithExistingEmail_ShouldThrowException() {
        // Given
        String username = "newuser";
        String email = "existing@example.com";
        String displayName = "Test User";

        when(userRepository.findByUsername(username)).thenReturn(Optional.empty());
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(testUser));

        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, 
            () -> userService.createUser(username, email, displayName));

        assertEquals("Email already exists", exception.getMessage());
        verify(userRepository).findByUsername(username);
        verify(userRepository).findByEmail(email);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should return user DTO when user exists by ID")
    void getUserById_WithExistingUser_ShouldReturnUserDTO() {
        // Given
        when(userRepository.findById(testUserId)).thenReturn(Optional.of(testUser));

        // When
        UserDTO result = userService.getUserById(testUserId);

        // Then
        assertNotNull(result);
        assertEquals(testUser.getId(), result.getId());
        assertEquals(testUser.getUsername(), result.getUsername());
        assertEquals(testUser.getEmail(), result.getEmail());
        
        verify(userRepository).findById(testUserId);
    }

    @Test
    @DisplayName("Should return null when user does not exist by ID")
    void getUserById_WithNonExistingUser_ShouldReturnNull() {
        // Given
        UUID nonExistingId = UUID.randomUUID();
        when(userRepository.findById(nonExistingId)).thenReturn(Optional.empty());

        // When
        UserDTO result = userService.getUserById(nonExistingId);

        // Then
        assertNull(result);
        verify(userRepository).findById(nonExistingId);
    }

    @Test
    @DisplayName("Should return user DTO when user exists by username")
    void getUserByUsername_WithExistingUser_ShouldReturnUserDTO() {
        // Given
        String username = "testuser";
        when(userRepository.findByUsername(username)).thenReturn(Optional.of(testUser));

        // When
        UserDTO result = userService.getUserByUsername(username);

        // Then
        assertNotNull(result);
        assertEquals(testUser.getId(), result.getId());
        assertEquals(testUser.getUsername(), result.getUsername());
        assertEquals(testUser.getEmail(), result.getEmail());
        
        verify(userRepository).findByUsername(username);
    }

    @Test
    @DisplayName("Should return null when user does not exist by username")
    void getUserByUsername_WithNonExistingUser_ShouldReturnNull() {
        // Given
        String username = "nonexistinguser";
        when(userRepository.findByUsername(username)).thenReturn(Optional.empty());

        // When
        UserDTO result = userService.getUserByUsername(username);

        // Then
        assertNull(result);
        verify(userRepository).findByUsername(username);
    }

    @Test
    @DisplayName("Should return UUID when user exists by user ID")
    void getIdByUserId_WithExistingUser_ShouldReturnUUID() {
        // Given
        Long userId = 123L;
        testUser.setUserId(userId);
        when(userRepository.findByUserId(userId)).thenReturn(Optional.of(testUser));

        // When
        UUID result = userService.getIdByUserId(userId);

        // Then
        assertNotNull(result);
        assertEquals(testUser.getId(), result);
        verify(userRepository).findByUserId(userId);
    }

    @Test
    @DisplayName("Should return null when user does not exist by user ID")
    void getIdByUserId_WithNonExistingUser_ShouldReturnNull() {
        // Given
        Long userId = 999L;
        when(userRepository.findByUserId(userId)).thenReturn(Optional.empty());

        // When
        UUID result = userService.getIdByUserId(userId);

        // Then
        assertNull(result);
        verify(userRepository).findByUserId(userId);
    }
}