package com.midlinex.collab_service.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.midlinex.collab_service.model.User;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    
    Optional<User> findByEmail(String email);
    
    Optional<User> findByUsername(String username);
    
    Optional<User> findByUserId(Long userId);
    
    boolean existsByEmail(String email);
    
    boolean existsByUsername(String username);
    
    List<User> findByStatus(String status);
    
    List<User> findByUsernameContainingIgnoreCaseOrEmailContainingIgnoreCase(String username, String email);
    
    /**
     * Find users who have had private message conversations with the given user,
     * ordered by the timestamp of their most recent message
     */
    @Query("SELECT DISTINCT u FROM User u " +
           "JOIN PrivateChatMessage p ON (p.sender.id = u.id OR p.recipient.id = u.id) " +
           "WHERE (p.sender.id = :userId OR p.recipient.id = :userId) " +
           "AND u.id != :userId " +
           "ORDER BY u.id")
    List<User> findUsersWithRecentMessages(@Param("userId") UUID userId, Pageable pageable);
    
    /**
     * Count users who have had private message conversations with the given user
     */
    @Query("SELECT COUNT(DISTINCT u) FROM User u " +
           "JOIN PrivateChatMessage p ON (p.sender.id = u.id OR p.recipient.id = u.id) " +
           "WHERE (p.sender.id = :userId OR p.recipient.id = :userId) " +
           "AND u.id != :userId")
    Long countUsersWithMessages(@Param("userId") UUID userId);
}
