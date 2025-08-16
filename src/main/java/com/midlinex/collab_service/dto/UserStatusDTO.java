package com.midlinex.collab_service.dto;

import java.time.Instant;
import java.util.UUID;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserStatusDTO {
    private UUID userId;
    private String username;
    private String displayName;
    private String status;
    private Instant lastSeen;
    private boolean isOnline;
}
