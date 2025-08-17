package com.midlinex.collab_service.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@AllArgsConstructor
public class ChatMessageDTO {

    private UUID id;
    private UUID senderId;
    private String content;
    private String encryptedContent;
    private MessageType type;
    private ChatType chatType;
    
    // For private messages
    private UUID recipientId;
    
    // For group messages
    private UUID groupId;
    private List<UUID> recipientIds;
    
    // File related fields
    private String fileUrl;
    private String fileName;
    private Long fileSize;
    private String fileType;
    
    // Encryption
    private UUID encryptionKeyId;
    
    // Timestamps
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", timezone = "UTC")
    private Instant createdAt;
    
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", timezone = "UTC")
    private Instant deliveredAt;
    
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", timezone = "UTC")
    private Instant readAt;
    
    @Builder.Default
    private Boolean isEdited = false;
    
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", timezone = "UTC")
    private Instant editedAt;
    
    // For WebSocket communication
    private String chatId; // Generated chat ID for private chats


    public enum MessageType {
        TEXT,
        FILE,
        IMAGE,
        SYSTEM
    }

    public enum ChatType {
        PRIVATE,
        GROUP
    }
}
