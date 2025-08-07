package com.midlinex.collab_service.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.midlinex.collab_service.model.Group;

@Repository
public interface GroupRepository extends JpaRepository<Group, String> {
    
    Optional<Group> findByName(String name);
    
    List<Group> findByCreatedById(String createdById);
    
    boolean existsByName(String name);
    
    List<Group> findByNameContainingIgnoreCase(String name);
}
