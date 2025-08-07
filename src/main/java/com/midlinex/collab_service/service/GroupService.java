package com.midlinex.collab_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.midlinex.collab_service.dto.GroupDTO;
import com.midlinex.collab_service.model.Group;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.GroupRepository;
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
public class GroupService {

    private final GroupRepository groupRepository;
    private final UserRepository userRepository;

    /**
     * Create a new group
     */
    public GroupDTO createGroup(String name, String description, String createdByUserId) {
        // Find the creator user
        User creator = userRepository.findById(createdByUserId)
                .orElseThrow(() -> new RuntimeException("Creator user not found"));

        Group group = new Group();
        group.setId(UUID.randomUUID().toString());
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
    public GroupDTO getGroupById(String groupId) {
        return groupRepository.findById(groupId)
                .map(this::convertToDTO)
                .orElse(null);
    }

    /**
     * Update group information
     */
    public GroupDTO updateGroup(String groupId, String name, String description) {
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
    public void deleteGroup(String groupId) {
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        groupRepository.delete(group);
        log.info("Deleted group: {}", groupId);
    }

    /**
     * Add member to group
     */
    public void addMember(String groupId, String userId) {
        groupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        // Note: This would require a UserGroup entity or group membership tracking
        // For now, we'll just log the action
        log.info("Adding user {} to group {}", userId, groupId);
        // Implementation depends on your group membership model
    }

    /**
     * Remove member from group
     */
    public void removeMember(String groupId, String userId) {
        groupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        log.info("Removing user {} from group {}", userId, groupId);
        // Implementation depends on your group membership model
    }

    /**
     * Get group members
     */
    @Transactional(readOnly = true)
    public List<String> getGroupMembers(String groupId) {
        groupRepository.findById(groupId)
                .orElseThrow(() -> new RuntimeException("Group not found"));

        // This would require a UserGroup entity or group membership tracking
        // For now, return empty list
        log.info("Getting members for group {}", groupId);
        return List.of();
    }

    /**
     * Get user's groups
     */
    @Transactional(readOnly = true)
    public List<GroupDTO> getUserGroups(String userId) {
        // This would require a UserGroup entity or group membership tracking
        // For now, return empty list
        log.info("Getting groups for user {}", userId);
        return List.of();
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
}
