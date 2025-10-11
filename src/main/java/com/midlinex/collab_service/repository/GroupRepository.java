package com.midlinex.collab_service.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.midlinex.collab_service.model.Group;

@Repository
public interface GroupRepository extends JpaRepository<Group, UUID> {
    
    Optional<Group> findByName(String name);
    
    Optional<Group> findByGroupId(Long groupId);
    
    List<Group> findByCreatedById(UUID createdById);
    
    boolean existsByName(String name);
    
    List<Group> findByNameContainingIgnoreCase(String name);
    
    /**
     * Find groups where the user has participated in conversations,
     * ordered by the timestamp of the most recent message
     */
    @Query("SELECT DISTINCT g FROM Group g " +
           "JOIN GroupChatMessage gcm ON gcm.group.id = g.id " +
           "WHERE gcm.sender.id = :userId " +
           "ORDER BY g.id")
    List<Group> findGroupsWithRecentMessages(@Param("userId") UUID userId, Pageable pageable);
    
    /**
     * Count groups where the user has participated in conversations
     */
    @Query("SELECT COUNT(DISTINCT g) FROM Group g " +
           "JOIN GroupChatMessage gcm ON gcm.group.id = g.id " +
           "WHERE gcm.sender.id = :userId")
    Long countGroupsWithMessages(@Param("userId") UUID userId);
    
    /**
     * Find groups where the user is a member
     */
    @Query("SELECT g FROM Group g " +
           "JOIN GroupMember gm ON gm.group.id = g.id " +
           "WHERE gm.user.id = :userId " +
           "ORDER BY gm.joinedAt DESC")
    List<Group> findGroupsByUserId(@Param("userId") UUID userId);
}
