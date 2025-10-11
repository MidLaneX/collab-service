package com.midlinex.collab_service.dto;

import java.time.Instant;
import java.util.UUID;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserDTO {
    private UUID id;
    private String username;
    private String email;
    private String displayName;
    private String status;
    private String profilePictureUrl;
    private Instant createdAt;
    private Instant lastSeen;
    private boolean isOnline;
}
