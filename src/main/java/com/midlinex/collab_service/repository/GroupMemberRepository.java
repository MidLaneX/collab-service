package com.midlinex.collab_service.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.midlinex.collab_service.model.GroupMember;
import com.midlinex.collab_service.model.GroupMemberId;

@Repository
public interface GroupMemberRepository extends JpaRepository<GroupMember, GroupMemberId> {
    
    /**
     * Find all group members for a specific group
     */
    List<GroupMember> findByGroupId(UUID groupId);
    
    /**
     * Find all groups for a specific user
     */
    List<GroupMember> findByUserId(UUID userId);
    
    /**
     * Check if a user is a member of a specific group
     */
    boolean existsByGroupIdAndUserId(UUID groupId, UUID userId);
    
    /**
     * Find a specific group membership
     */
    Optional<GroupMember> findByGroupIdAndUserId(UUID groupId, UUID userId);
    
    /**
     * Count members in a group
     */
    long countByGroupId(UUID groupId);
    
    /**
     * Find group members with specific role
     */
    @Query("SELECT gm FROM GroupMember gm WHERE gm.group.id = :groupId AND gm.role = :role")
    List<GroupMember> findByGroupIdAndRole(@Param("groupId") UUID groupId, @Param("role") String role);
}
