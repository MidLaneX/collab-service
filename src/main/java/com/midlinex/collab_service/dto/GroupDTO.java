package com.midlinex.collab_service.dto;

import java.time.Instant;
import java.util.List;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class GroupDTO {
    private String id;
    private String name;
    private String description;
    private String createdBy;
    private Instant createdAt;
    private Instant updatedAt;
    private List<String> memberIds;
    private int memberCount;
}
