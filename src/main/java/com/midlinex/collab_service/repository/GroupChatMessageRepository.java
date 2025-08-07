package com.midlinex.collab_service.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.midlinex.collab_service.model.GroupChatMessage;

@Repository
public interface GroupChatMessageRepository extends JpaRepository<GroupChatMessage, UUID> {

    // Find group messages
    @Query("SELECT m FROM GroupChatMessage m WHERE " +
           "m.group.id = :groupId " +
           "ORDER BY m.createdAt DESC")
    Page<GroupChatMessage> findGroupMessages(
            @Param("groupId") String groupId, 
            Pageable pageable);

    // Find messages by sender
    List<GroupChatMessage> findBySenderIdOrderByCreatedAtDesc(String senderId);

    // Find messages after a certain timestamp
    @Query("SELECT m FROM GroupChatMessage m WHERE " +
           "m.createdAt > :timestamp AND " +
           "m.group.id = :groupId " +
           "ORDER BY m.createdAt ASC")
    List<GroupChatMessage> findNewMessages(
            @Param("groupId") String groupId,
            @Param("timestamp") Instant timestamp);

    // Find messages with files
    List<GroupChatMessage> findByTypeOrderByCreatedAtDesc(String type);
}
