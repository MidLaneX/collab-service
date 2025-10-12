package com.midlinex.collab_service.service;

import com.midlinex.collab_service.dto.GroupDTO;
import com.midlinex.collab_service.model.Group;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.GroupMemberRepository;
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
@DisplayName("GroupService Unit Tests")
public class GroupServiceTest {

    @Mock
    private GroupRepository groupRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private GroupMemberRepository groupMemberRepository;

    @InjectMocks
    private GroupService groupService;

    private User testUser;
    private Group testGroup;
    private UUID testUserId;
    private UUID testGroupId;

    @BeforeEach
    void setUp() {
        testUserId = UUID.randomUUID();
        testGroupId = UUID.randomUUID();
        testUser = createTestUser();
        testGroup = createTestGroup();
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

    private Group createTestGroup() {
        Group group = new Group();
        group.setId(testGroupId);
        group.setName("Test Group");
        group.setDescription("Test Description");
        group.setCreatedBy(testUser);
        group.setCreatedAt(Instant.now());
        group.setUpdatedAt(Instant.now());
        return group;
    }

    @Test
    @DisplayName("Should create group successfully with valid data")
    void createGroup_WithValidData_ShouldReturnGroupDTO() {
        // Given
        String name = "New Group";
        String description = "New Description";
        
        when(userRepository.findById(testUserId)).thenReturn(Optional.of(testUser));
        when(groupRepository.save(any(Group.class))).thenReturn(testGroup);

        // When
        GroupDTO result = groupService.createGroup(name, description, testUserId);

        // Then
        assertNotNull(result);
        assertEquals(testGroup.getId(), result.getId());
        assertEquals(testGroup.getName(), result.getName());
        assertEquals(testGroup.getDescription(), result.getDescription());
        
        verify(userRepository).findById(testUserId);
        verify(groupRepository).save(any(Group.class));
    }

    @Test
    @DisplayName("Should throw exception when creator user not found")
    void createGroup_WithNonExistingUser_ShouldThrowException() {
        // Given
        String name = "New Group";
        String description = "New Description";
        UUID nonExistingUserId = UUID.randomUUID();
        
        when(userRepository.findById(nonExistingUserId)).thenReturn(Optional.empty());

        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, 
            () -> groupService.createGroup(name, description, nonExistingUserId));

        assertEquals("Creator user not found", exception.getMessage());
        verify(userRepository).findById(nonExistingUserId);
        verify(groupRepository, never()).save(any(Group.class));
    }

    @Test
    @DisplayName("Should return group DTO when group exists by ID")
    void getGroupById_WithExistingGroup_ShouldReturnGroupDTO() {
        // Given
        when(groupRepository.findById(testGroupId)).thenReturn(Optional.of(testGroup));

        // When
        GroupDTO result = groupService.getGroupById(testGroupId);

        // Then
        assertNotNull(result);
        assertEquals(testGroup.getId(), result.getId());
        assertEquals(testGroup.getName(), result.getName());
        assertEquals(testGroup.getDescription(), result.getDescription());
        
        verify(groupRepository).findById(testGroupId);
    }

    @Test
    @DisplayName("Should return null when group does not exist by ID")
    void getGroupById_WithNonExistingGroup_ShouldReturnNull() {
        // Given
        UUID nonExistingId = UUID.randomUUID();
        when(groupRepository.findById(nonExistingId)).thenReturn(Optional.empty());

        // When
        GroupDTO result = groupService.getGroupById(nonExistingId);

        // Then
        assertNull(result);
        verify(groupRepository).findById(nonExistingId);
    }

    @Test
    @DisplayName("Should update group successfully with valid data")
    void updateGroup_WithValidData_ShouldReturnUpdatedGroupDTO() {
        // Given
        String newName = "Updated Group";
        String newDescription = "Updated Description";
        
        when(groupRepository.findById(testGroupId)).thenReturn(Optional.of(testGroup));
        when(groupRepository.save(any(Group.class))).thenReturn(testGroup);

        // When
        GroupDTO result = groupService.updateGroup(testGroupId, newName, newDescription);

        // Then
        assertNotNull(result);
        verify(groupRepository).findById(testGroupId);
        verify(groupRepository).save(any(Group.class));
    }

    @Test
    @DisplayName("Should update group with null name - only description updated")
    void updateGroup_WithNullName_ShouldUpdateOnlyDescription() {
        // Given
        String newDescription = "Updated Description";
        
        when(groupRepository.findById(testGroupId)).thenReturn(Optional.of(testGroup));
        when(groupRepository.save(any(Group.class))).thenReturn(testGroup);

        // When
        GroupDTO result = groupService.updateGroup(testGroupId, null, newDescription);

        // Then
        assertNotNull(result);
        verify(groupRepository).findById(testGroupId);
        verify(groupRepository).save(any(Group.class));
    }

    @Test
    @DisplayName("Should throw exception when updating non-existing group")
    void updateGroup_WithNonExistingGroup_ShouldThrowException() {
        // Given
        UUID nonExistingId = UUID.randomUUID();
        String newName = "Updated Group";
        String newDescription = "Updated Description";
        
        when(groupRepository.findById(nonExistingId)).thenReturn(Optional.empty());

        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, 
            () -> groupService.updateGroup(nonExistingId, newName, newDescription));

        assertEquals("Group not found", exception.getMessage());
        verify(groupRepository).findById(nonExistingId);
        verify(groupRepository, never()).save(any(Group.class));
    }

    @Test
    @DisplayName("Should delete group successfully when group exists")
    void deleteGroup_WithExistingGroup_ShouldDeleteSuccessfully() {
        // Given
        when(groupRepository.findById(testGroupId)).thenReturn(Optional.of(testGroup));

        // When
        assertDoesNotThrow(() -> groupService.deleteGroup(testGroupId));

        // Then
        verify(groupRepository).findById(testGroupId);
        verify(groupRepository).delete(testGroup);
    }

    @Test
    @DisplayName("Should throw exception when deleting non-existing group")
    void deleteGroup_WithNonExistingGroup_ShouldThrowException() {
        // Given
        UUID nonExistingId = UUID.randomUUID();
        when(groupRepository.findById(nonExistingId)).thenReturn(Optional.empty());

        // When & Then
        RuntimeException exception = assertThrows(RuntimeException.class, 
            () -> groupService.deleteGroup(nonExistingId));

        assertEquals("Group not found", exception.getMessage());
        verify(groupRepository).findById(nonExistingId);
        verify(groupRepository, never()).delete(any(Group.class));
    }
}