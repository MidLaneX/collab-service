package com.midlinex.collab_service.service;

import com.midlinex.collab_service.dto.*;
import com.midlinex.collab_service.model.EncryptionKey;
import com.midlinex.collab_service.model.Group;
import com.midlinex.collab_service.model.GroupMember;
import com.midlinex.collab_service.model.GroupMemberId;
import com.midlinex.collab_service.model.User;
import com.midlinex.collab_service.repository.EncryptionKeyRepository;
import com.midlinex.collab_service.repository.GroupMemberRepository;
import com.midlinex.collab_service.repository.GroupRepository;
import com.midlinex.collab_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaEventListenerService {

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final EncryptionKeyRepository encryptionKeyRepository;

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
            
            // Setup encryption for user (optional - for future private chats)
            createEncryptionKeyForUser(savedUser);
            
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
    @KafkaListener(
        topics = "team-created", 
        groupId = "collab-service-group",
        containerFactory = "teamCreatedKafkaListenerContainerFactory"
    )
    public void handleTeamCreatedEvent(TeamCreatedEvent event) {
        try {
            log.info("🎯 Received team created event: teamId={}, teamName={}, ownerId={}", 
                    event.getTeamId(), event.getTeamName(), event.getOwnerId());

            // Check if group already exists by group_id (with a fresh query)
            Optional<Group> existingGroup = groupRepository.findByGroupId(event.getTeamId());
            if (existingGroup.isPresent()) {
                log.info("✓ Group with groupId {} already exists in collab service, skipping creation", 
                        event.getTeamId());
                return;
            }

            // Find the creator user by user_id
            log.info("🔍 Looking for creator user with userId: {}", event.getOwnerId());
            Optional<User> creatorOpt = userRepository.findByUserId(event.getOwnerId());
            if (creatorOpt.isEmpty()) {
                log.warn("⚠️ Creator user not found with userId: {} - user may not have been synced yet. Skipping group creation.", 
                        event.getOwnerId());
                log.info("💡 This is likely a race condition. The user-registered event should sync the user soon.");
                // Don't throw exception - let the event be consumed
                // The team can be created manually later or when the event is replayed
                return;
            }
            User creator = creatorOpt.get();
            log.info("✓ Found creator user: id={}, userId={}, username={}", 
                    creator.getId(), creator.getUserId(), creator.getUsername());

            // Create new group in collab service
            log.info("📝 Creating new group in collab service...");
            Group group = new Group();
            // Don't manually set ID - let JPA generate it
            group.setGroupId(event.getTeamId()); // Reference to user service team ID
            group.setName(event.getTeamName());
            group.setDescription(event.getDescription());
            group.setCreatedBy(creator);
            group.setCreatedAt(Instant.now());
            group.setUpdatedAt(Instant.now());

            // Use saveAndFlush to ensure immediate persistence
            Group savedGroup;
            try {
                savedGroup = groupRepository.saveAndFlush(group);
                log.info("✅ Group saved to database successfully!");
            } catch (Exception saveException) {
                log.error("❌ Error saving group: {}", saveException.getMessage(), saveException);
                // If save fails, check if group was created by another concurrent process
                Optional<Group> existingAfterError = groupRepository.findByGroupId(event.getTeamId());
                if (existingAfterError.isPresent()) {
                    log.info("✓ Group was created by another process during save attempt, using existing group");
                    savedGroup = existingAfterError.get();
                } else {
                    throw saveException; // Re-throw if it's a different error
                }
            }
            
            log.info("✅ Successfully created group in collab service: id={}, groupId={}, name={}", 
                    savedGroup.getId(), savedGroup.getGroupId(), savedGroup.getName());

            // Create encryption key for the group
            log.info("🔐 Creating encryption key for group...");
            createEncryptionKeyForGroup(savedGroup, creator);

            // Add the creator as an admin member
            log.info("👤 Adding creator as admin member to group...");
            addMemberToGroup(savedGroup, creator, "admin");
            log.info("✅ Team created event processed successfully for teamId={}", event.getTeamId());

        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            log.error("❌ Data integrity violation during group creation: {}", e.getMessage(), e);
            log.info("⚠️ This might be due to: duplicate group_id, missing foreign key, or constraint violation");
            log.info("✓ Treating as successful duplicate - event already processed");
        } catch (org.springframework.orm.ObjectOptimisticLockingFailureException e) {
            log.error("❌ Optimistic locking failure during group creation: {}", e.getMessage(), e);
            log.info("⚠️ Possible concurrent modification detected");
            log.info("✓ Skipping event - will be reprocessed if needed");
        } catch (Exception e) {
            log.error("❌❌❌ CRITICAL ERROR processing team created event for teamId: {} - {}", 
                    event.getTeamId(), e.getMessage(), e);
            log.error("Stack trace:", e);
            // Don't throw exception to avoid infinite retries
            log.warn("⚠️ Skipping event to prevent infinite retry loop");
        }
    }

    /**
     * Listen for member added to team events from user-service
     * Add corresponding member to group in collab-service database
     */
    @KafkaListener(
        topics = "member-added-to-team", 
        groupId = "collab-service-group",
        containerFactory = "memberAddedToTeamKafkaListenerContainerFactory"
    )
    public void handleMemberAddedToTeamEvent(MemberAddedToTeamEvent event) {
        try {
            log.info("Received member added to team event: teamId={}, memberId={}, role={}", 
                    event.getTeamId(), event.getMemberId(), event.getRole());

            // Find the group by group_id
            Optional<Group> groupOpt = groupRepository.findByGroupId(event.getTeamId());
            if (groupOpt.isEmpty()) {
                log.warn("Group not found with groupId: {} - it may not have been created yet. Skipping member addition.", 
                        event.getTeamId());
                log.info("This is likely a race condition. The team-created event should create the group soon.");
                // Don't throw exception - let the event be consumed
                return;
            }
            Group group = groupOpt.get();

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
            log.warn("Skipping event to prevent infinite retry loop");
        }
    }

    /**
     * Listen for team member removed events from user-service
     * Remove corresponding member from group in collab-service database
     */
    @KafkaListener(
        topics = "team-member-removed", 
        groupId = "collab-service-group",
        containerFactory = "teamMemberRemovedKafkaListenerContainerFactory"
    )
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
    @KafkaListener(
        topics = "team-member-added", 
        groupId = "collab-service-group",
        containerFactory = "teamMemberAddedKafkaListenerContainerFactory"
    )
    public void handleTeamMemberAddedEvent(TeamMemberAddedEvent event) {
        try {
            log.info("Received team member added event: teamId={}, userId={}, role={}, teamName={}", 
                    event.getTeamId(), event.getUserId(), event.getRole(), event.getTeamName());

            // Find the group by group_id
            Optional<Group> groupOpt = groupRepository.findByGroupId(event.getTeamId());
            if (groupOpt.isEmpty()) {
                log.warn("Group not found with groupId: {} - it may not have been created yet. Skipping member addition.", 
                        event.getTeamId());
                log.info("This is likely a race condition. The team-created event should create the group soon.");
                // Don't throw exception - let the event be consumed
                return;
            }
            Group group = groupOpt.get();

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
            log.warn("Skipping event to prevent infinite retry loop");
        }
    }

    /**
     * Helper method to add a member to a group
     * Converts role to lowercase to match database constraint
     * Checks for duplicate membership to prevent constraint violations
     */
    private void addMemberToGroup(Group group, User member, String role) {
        // Check if member already exists in the group
        boolean memberExists = groupMemberRepository.existsByGroupIdAndUserId(group.getId(), member.getId());
        
        if (memberExists) {
            log.info("⚠️ Member {} is already in group {} - skipping duplicate addition", 
                    member.getUsername(), group.getName());
            return;
        }
        
        GroupMember groupMember = new GroupMember();
        GroupMemberId groupMemberId = new GroupMemberId();
        groupMemberId.setGroupId(group.getId());
        groupMemberId.setUserId(member.getId());
        
        groupMember.setId(groupMemberId);
        groupMember.setGroup(group);
        groupMember.setUser(member);
        
        // Convert role to lowercase to match database constraint CHECK (role IN ('member', 'admin'))
        // Handles: ADMIN/Admin -> admin, MEMBER/Member -> member, OWNER -> admin
        String normalizedRole = role != null ? role.toLowerCase() : "member";
        // Map OWNER role to admin (OWNER is a user-service concept, admin is our DB concept)
        if ("owner".equals(normalizedRole)) {
            normalizedRole = "admin";
        }
        groupMember.setRole(normalizedRole);
        groupMember.setJoinedAt(Instant.now());

        groupMemberRepository.save(groupMember);
        log.info("Successfully added member {} to group {} with role {}", 
                member.getUsername(), group.getName(), groupMember.getRole());
    }

    /**
     * Helper method to create encryption key for a group
     */
    private void createEncryptionKeyForGroup(Group group, User creator) {
        try {
            // Check if encryption key already exists for this group
            Optional<EncryptionKey> existingKey = encryptionKeyRepository
                    .findActiveByChatTypeAndChatId("GROUP", group.getId().toString());
            
            if (existingKey.isPresent()) {
                log.info("✓ Encryption key already exists for group {}, skipping creation", group.getName());
                return;
            }

            // Generate a random encryption key (256-bit AES key)
            byte[] keyBytes = new byte[32]; // 256 bits
            SecureRandom secureRandom = new SecureRandom();
            secureRandom.nextBytes(keyBytes);
            String keyData = Base64.getEncoder().encodeToString(keyBytes);

            // Create encryption key entity
            EncryptionKey encryptionKey = new EncryptionKey();
            encryptionKey.setKeyData(keyData);
            encryptionKey.setChatType("GROUP");
            encryptionKey.setChatIdentifier(group.getId().toString());
            encryptionKey.setCreatedBy(creator);
            encryptionKey.setCreatedAt(Instant.now());
            encryptionKey.setIsActive(true);

            encryptionKeyRepository.save(encryptionKey);
            log.info("🔐 Successfully created encryption key for group: {}", group.getName());

        } catch (Exception e) {
            log.error("❌ Error creating encryption key for group {}: {}", group.getName(), e.getMessage(), e);
            // Don't throw - encryption key creation failure shouldn't block group creation
            log.warn("⚠️ Group was created but encryption key creation failed - key can be generated later");
        }
    }

    /**
     * Helper method to create encryption key for a user (personal encryption key)
     * This key can be used for private chat encryption and key exchange
     */
    private void createEncryptionKeyForUser(User user) {
        try {
            log.info("🔐 Creating personal encryption key for user: {}", user.getUsername());
            
            // Check if encryption key already exists for this user
            Optional<EncryptionKey> existingKey = encryptionKeyRepository
                    .findActiveByChatTypeAndChatId("PRIVATE", user.getId().toString());
            
            if (existingKey.isPresent()) {
                log.info("✓ Personal encryption key already exists for user {}, skipping creation", user.getUsername());
                return;
            }

            // Generate a random encryption key (256-bit AES key) for the user
            byte[] keyBytes = new byte[32]; // 256 bits
            SecureRandom secureRandom = new SecureRandom();
            secureRandom.nextBytes(keyBytes);
            String keyData = Base64.getEncoder().encodeToString(keyBytes);

            // Create encryption key entity
            // chat_identifier is the user's UUID for personal keys
            EncryptionKey encryptionKey = new EncryptionKey();
            encryptionKey.setKeyData(keyData);
            encryptionKey.setChatType("PRIVATE");
            encryptionKey.setChatIdentifier(user.getId().toString());
            encryptionKey.setCreatedBy(user);
            encryptionKey.setCreatedAt(Instant.now());
            encryptionKey.setIsActive(true);

            encryptionKeyRepository.save(encryptionKey);
            log.info("🔐 Successfully created personal encryption key for user: {}", user.getUsername());
            
        } catch (Exception e) {
            log.error("❌ Error creating encryption key for user {}: {}", user.getUsername(), e.getMessage(), e);
            // Don't throw - encryption key creation failure shouldn't block user registration
            log.warn("⚠️ User was created but encryption key creation failed - key can be generated later");
        }
    }
}