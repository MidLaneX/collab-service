package com.midlinex.collab_service.dto;

import java.time.Instant;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserDTO {
    private String id;
    private String username;
    private String email;
    private String displayName;
    private String status;
    private Instant createdAt;
    private Instant lastSeen;
    private boolean isOnline;
}
