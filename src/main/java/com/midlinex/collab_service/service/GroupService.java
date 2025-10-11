package com.midlinex.collab_service.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.midlinex.collab_service.dto.GroupDTO;
import com.midlinex.collab_service.dto.UserDTO;
import com.midlinex.collab_service.model.Group;
import com.midlinex.collab_service.model.GroupMember;
import com.midlinex.collab_service.model.GroupMemberId;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.GroupMemberRepository;
import com.midlinex.collab_service.repository.GroupRepository;
import com.midlinex.collab_service.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class GroupService {

    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final GroupMemberRepository groupMemberRepository;

    /**
     * Create a new group
     */
    public GroupDTO createGroup(String name, String description, UUID createdByUserId) {
        // Find the creator user
        User creator = userRepository.findById(createdByUserId)
                .orElseThrow(() -> new RuntimeException("Creator user not found"));

        Group group = new Group();
        group.setId(UUID.randomUUID());
        group.setName(name);
        group.setDescription(description);
        group.setCreatedBy(creator);
        group.setCreatedAt(Instant.now());
        group.setUpdatedAt(Instant.now());

        Group savedGroup = groupRepository.save(group);
        log.info("Created new group: {}", savedGroup.getName());

        return convertToDTO(savedGroup);
    }

    /**
     * Get group by ID
     */
    @Transactional(readOnly = true)
    public GroupDTO getGroupById(UUID groupId) {
        return groupRepository.findById(groupId)
                .map(this::convertToDTO)
                .orElse(null);
    }

    /**
     * Update group information
     */
    public GroupDTO updateGroup(UUID groupId, String name, String description) {
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        if (name != null) {
            group.setName(name);
        }

        if (description != null) {
            group.setDescription(description);
        }

        group.setUpdatedAt(Instant.now());
        Group updatedGroup = groupRepository.save(group);
        return convertToDTO(updatedGroup);
    }

    /**
     * Delete group
     */
    public void deleteGroup(UUID groupId) {
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        groupRepository.delete(group);
        log.info("Deleted group: {}", groupId);
    }

    /**
     * Add member to group
     */
    public void addMember(UUID groupId, UUID userId) {
        // Verify group exists
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));
        
        // Verify user exists
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        // Check if user is already a member
        if (groupMemberRepository.existsByGroupIdAndUserId(groupId, userId)) {
            throw new RuntimeException("User is already a member of this group");
        }
        
        // Create group membership
        GroupMember groupMember = new GroupMember();
        GroupMemberId memberId = new GroupMemberId();
        memberId.setGroupId(groupId);
        memberId.setUserId(userId);
        
        groupMember.setId(memberId);
        groupMember.setGroup(group);
        groupMember.setUser(user);
        groupMember.setJoinedAt(Instant.now());
        groupMember.setRole("member"); // Default role
        
        groupMemberRepository.save(groupMember);
        log.info("Added user {} to group {} as member", userId, groupId);
    }

    /**
     * Remove member from group
     */
    public void removeMember(UUID groupId, UUID userId) {
        // Verify group exists
        groupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));
        
        // Find the membership
        Optional<GroupMember> membershipOpt = groupMemberRepository.findByGroupIdAndUserId(groupId, userId);
        if (membershipOpt.isEmpty()) {
            throw new RuntimeException("User is not a member of this group");
        }
        
        // Remove the membership
        groupMemberRepository.delete(membershipOpt.get());
        log.info("Removed user {} from group {}", userId, groupId);
    }

    /**
     * Get group members
     */
    @Transactional(readOnly = true)
    public List<UserDTO> getGroupMembers(UUID groupId) {
        // Verify group exists
        groupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        // Get all members of the group
        List<GroupMember> members = groupMemberRepository.findByGroupId(groupId);
        
        // Convert to list of UserDTOs with full details
        List<UserDTO> memberDTOs = members.stream()
                .map(member -> convertUserToDTO(member.getUser()))
                .collect(Collectors.toList());
                
        log.info("Found {} members for group {}", memberDTOs.size(), groupId);
        return memberDTOs;
    }
    
    /**
     * Convert User entity to UserDTO
     */
    private UserDTO convertUserToDTO(User user) {
        return UserDTO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .status(user.getStatus())
                .createdAt(user.getCreatedAt())
                .lastSeen(user.getLastActiveAt())
                .isOnline("online".equalsIgnoreCase(user.getStatus()))
                .build();
    }

    /**
     * Get user's groups
     */
    @Transactional(readOnly = true)
    public List<GroupDTO> getUserGroups(UUID userId) {
        log.info("Getting groups for user {}", userId);
        
        // Verify user exists
        userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found: " + userId));
        
        // Get groups where the user is a member
        List<Group> userGroups = groupRepository.findGroupsByUserId(userId);
        
        // Convert to DTOs
        List<GroupDTO> groupDTOs = userGroups.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
                
        log.info("Found {} groups for user {}", groupDTOs.size(), userId);
        return groupDTOs;
    }

    /**
     * Search groups by name
     */
    @Transactional(readOnly = true)
    public List<GroupDTO> searchGroups(String query) {
        return groupRepository.findByNameContainingIgnoreCase(query)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Convert Group entity to GroupDTO
     */
    private GroupDTO convertToDTO(Group group) {
        // Get actual member count and member IDs
        List<GroupMember> members = groupMemberRepository.findByGroupId(group.getId());
        List<UUID> memberIds = members.stream()
                .map(member -> member.getUser().getId())
                .collect(Collectors.toList());
                
        return GroupDTO.builder()
                .id(group.getId())
                .name(group.getName())
                .description(group.getDescription())
                .createdBy(group.getCreatedBy().getId())
                .createdAt(group.getCreatedAt())
                .updatedAt(group.getUpdatedAt())
                .memberIds(memberIds)
                .memberCount(members.size())
                .build();
    }
}
