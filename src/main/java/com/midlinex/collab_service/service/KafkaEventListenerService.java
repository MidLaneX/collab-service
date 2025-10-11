package com.midlinex.collab_service.service;

import com.midlinex.collab_service.dto.*;
import com.midlinex.collab_service.model.Group;
import com.midlinex.collab_service.model.GroupMember;
import com.midlinex.collab_service.model.GroupMemberId;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.GroupMemberRepository;
import com.midlinex.collab_service.repository.GroupRepository;
import com.midlinex.collab_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaEventListenerService {

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;

    /**
     * Listen for user registration events from user-service
     * Create corresponding user in collab-service database
     */
    @KafkaListener(topics = "user-registered", groupId = "collab-service-group")
    public void handleUserRegisteredEvent(UserRegisteredEvent event) {
        log.info("=== KAFKA EVENT RECEIVED ===");
        log.info("Received user registered event: userId={}, email={}, name={}, eventType={}", 
                event.getUserId(), event.getEmail(), event.getName(), event.getEventType());
        log.info("Event details: {}", event);

        try {
            // Check if user already exists by user_id (with additional safety check)
            Optional<User> existingUser = userRepository.findByUserId(event.getUserId());
            if (existingUser.isPresent()) {
                log.info("✓ User with userId {} already exists in collab service, event already processed - skipping", 
                        event.getUserId());
                return;
            }

            // Double-check by email to avoid duplicates
            Optional<User> existingByEmail = userRepository.findByEmail(event.getEmail());
            if (existingByEmail.isPresent()) {
                log.warn("⚠️ User with email {} already exists but userId doesn't match. Updating userId reference.", 
                        event.getEmail());
                User existingUserEntity = existingByEmail.get();
                existingUserEntity.setUserId(event.getUserId());
                userRepository.save(existingUserEntity);
                log.info("✅ Updated existing user with userId reference");
                return;
            }

            // Create new user in collab service
            User user = new User();
            user.setUserId(event.getUserId()); // Reference to user service ID
            
            // Extract username from email (everything before @)
            String username = event.getEmail();
            if (username != null && username.contains("@")) {
                username = username.substring(0, username.indexOf("@"));
            }
            user.setUsername(username);
            
            user.setEmail(event.getEmail());
            user.setProfilePictureUrl(event.getProfilePictureUrl());
            user.setStatus("offline");
            user.setCreatedAt(Instant.now());
            user.setUpdatedAt(Instant.now());
            user.setLastActiveAt(Instant.now());

            User savedUser = userRepository.save(user);
            log.info("✅ Successfully created user in collab service: id={}, userId={}, email={}", 
                    savedUser.getId(), savedUser.getUserId(), savedUser.getEmail());
            log.info("=== KAFKA EVENT PROCESSED ===");

        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            log.warn("⚠️ Data integrity violation - user likely already exists: {}", e.getMessage());
            log.info("✓ Treating as successful duplicate - event already processed");
        } catch (Exception e) {
            log.error("❌ Error processing user registered event for userId: {}, error: {}", 
                    event.getUserId(), e.getMessage());
            log.debug("Full stack trace:", e);
            log.warn("Skipping event to prevent infinite retry loop");
        }
    }

    /**
     * Listen for team creation events from user-service
     * Create corresponding group in collab-service database
     */
    @KafkaListener(topics = "team-created", groupId = "collab-service-group")
    public void handleTeamCreatedEvent(TeamCreatedEvent event) {
        try {
            log.info("Received team created event: teamId={}, teamName={}, ownerId={}", 
                    event.getTeamId(), event.getTeamName(), event.getOwnerId());

            // Check if group already exists by group_id
            Optional<Group> existingGroup = groupRepository.findByGroupId(event.getTeamId());
            if (existingGroup.isPresent()) {
                log.info("Group with groupId {} already exists in collab service, skipping creation", 
                        event.getTeamId());
                return;
            }

            // Find the creator user by user_id
            User creator = userRepository.findByUserId(event.getOwnerId())
                    .orElseThrow(() -> new RuntimeException("Creator user not found with userId: " + event.getOwnerId()));

            // Create new group in collab service
            Group group = new Group();
            group.setId(UUID.randomUUID());
            group.setGroupId(event.getTeamId()); // Reference to user service team ID
            group.setName(event.getTeamName());
            group.setDescription(event.getDescription());
            group.setCreatedBy(creator);
            group.setCreatedAt(Instant.now());
            group.setUpdatedAt(Instant.now());

            Group savedGroup = groupRepository.save(group);
            log.info("Successfully created group in collab service: id={}, groupId={}, name={}", 
                    savedGroup.getId(), savedGroup.getGroupId(), savedGroup.getName());

            // Add the creator as an admin member
            addMemberToGroup(savedGroup, creator, "admin");

        } catch (Exception e) {
            log.error("Error processing team created event for teamId: {}", 
                    event.getTeamId(), e);
            throw new RuntimeException("Failed to process team created event", e);
        }
    }

    /**
     * Listen for member added to team events from user-service
     * Add corresponding member to group in collab-service database
     */
    @KafkaListener(topics = "member-added-to-team", groupId = "collab-service-group")
    public void handleMemberAddedToTeamEvent(MemberAddedToTeamEvent event) {
        try {
            log.info("Received member added to team event: teamId={}, memberId={}, role={}", 
                    event.getTeamId(), event.getMemberId(), event.getRole());

            // Find the group by group_id
            Group group = groupRepository.findByGroupId(event.getTeamId())
                    .orElseThrow(() -> new RuntimeException("Group not found with groupId: " + event.getTeamId()));

            // Find the member user by user_id
            User member = userRepository.findByUserId(event.getMemberId())
                    .orElseThrow(() -> new RuntimeException("Member user not found with userId: " + event.getMemberId()));

            // Check if member is already in the group
            GroupMemberId groupMemberId = new GroupMemberId();
            groupMemberId.setGroupId(group.getId());
            groupMemberId.setUserId(member.getId());

            Optional<GroupMember> existingMember = groupMemberRepository.findById(groupMemberId);
            if (existingMember.isPresent()) {
                log.info("Member {} already exists in group {}, skipping addition", 
                        member.getUsername(), group.getName());
                return;
            }

            // Add member to group
            addMemberToGroup(group, member, event.getRole());

        } catch (Exception e) {
            log.error("Error processing member added to team event for teamId: {}, memberId: {}", 
                    event.getTeamId(), event.getMemberId(), e);
            throw new RuntimeException("Failed to process member added to team event", e);
        }
    }

    /**
     * Listen for team member removed events from user-service
     * Remove corresponding member from group in collab-service database
     */
    @KafkaListener(topics = "team-member-removed", groupId = "collab-service-group")
    public void handleTeamMemberRemovedEvent(TeamMemberRemovedEvent event) {
        try {
            log.info("Received team member removed event: teamId={}, memberId={}", 
                    event.getTeamId(), event.getMemberId());

            // Find the group by group_id
            Group group = groupRepository.findByGroupId(event.getTeamId())
                    .orElseThrow(() -> new RuntimeException("Group not found with groupId: " + event.getTeamId()));

            // Find the member user by user_id
            User member = userRepository.findByUserId(event.getMemberId())
                    .orElseThrow(() -> new RuntimeException("Member user not found with userId: " + event.getMemberId()));

            // Remove member from group
            GroupMemberId groupMemberId = new GroupMemberId();
            groupMemberId.setGroupId(group.getId());
            groupMemberId.setUserId(member.getId());

            Optional<GroupMember> existingMember = groupMemberRepository.findById(groupMemberId);
            if (existingMember.isPresent()) {
                groupMemberRepository.deleteById(groupMemberId);
                log.info("Successfully removed member {} from group {}", 
                        member.getUsername(), group.getName());
            } else {
                log.info("Member {} not found in group {}, skipping removal", 
                        member.getUsername(), group.getName());
            }

        } catch (Exception e) {
            log.error("Error processing team member removed event for teamId: {}, memberId: {}", 
                    event.getTeamId(), event.getMemberId(), e);
            throw new RuntimeException("Failed to process team member removed event", e);
        }
    }

    /**
     * Listen for team member added events from user-service (alternative event)
     * Add corresponding member to group in collab-service database
     */
    @KafkaListener(topics = "team-member-added", groupId = "collab-service-group")
    public void handleTeamMemberAddedEvent(TeamMemberAddedEvent event) {
        try {
            log.info("Received team member added event: teamId={}, userId={}, role={}, teamName={}", 
                    event.getTeamId(), event.getUserId(), event.getRole(), event.getTeamName());

            // Find the group by group_id
            Group group = groupRepository.findByGroupId(event.getTeamId())
                    .orElseThrow(() -> new RuntimeException("Group not found with groupId: " + event.getTeamId()));

            // Find the member user by user_id
            User member = userRepository.findByUserId(event.getUserId())
                    .orElseThrow(() -> new RuntimeException("Member user not found with userId: " + event.getUserId()));

            // Check if member is already in the group
            GroupMemberId groupMemberId = new GroupMemberId();
            groupMemberId.setGroupId(group.getId());
            groupMemberId.setUserId(member.getId());

            Optional<GroupMember> existingMember = groupMemberRepository.findById(groupMemberId);
            if (existingMember.isPresent()) {
                log.info("Member {} already exists in group {}, skipping addition", 
                        member.getUsername(), group.getName());
                return;
            }

            // Add member to group
            addMemberToGroup(group, member, event.getRole());

        } catch (Exception e) {
            log.error("Error processing team member added event for teamId: {}, userId: {}", 
                    event.getTeamId(), event.getUserId(), e);
            throw new RuntimeException("Failed to process team member added event", e);
        }
    }

    /**
     * Helper method to add a member to a group
     */
    private void addMemberToGroup(Group group, User member, String role) {
        GroupMember groupMember = new GroupMember();
        GroupMemberId groupMemberId = new GroupMemberId();
        groupMemberId.setGroupId(group.getId());
        groupMemberId.setUserId(member.getId());
        
        groupMember.setId(groupMemberId);
        groupMember.setGroup(group);
        groupMember.setUser(member);
        groupMember.setRole(role != null ? role : "member");
        groupMember.setJoinedAt(Instant.now());

        groupMemberRepository.save(groupMember);
        log.info("Successfully added member {} to group {} with role {}", 
                member.getUsername(), group.getName(), groupMember.getRole());
    }
}