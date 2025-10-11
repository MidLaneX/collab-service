package com.midlinex.collab_service.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSetter;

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
    private String senderName; // Sender's username for display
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
    private UUID fileId; // ID of the file in file_metadata table
    private FileAttachment fileAttachment; // Full file details for response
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

    // Custom setters for UUID string conversion
    @JsonSetter("senderId")
    public void setSenderIdFromString(Object senderId) {
        if (senderId instanceof String) {
            this.senderId = UUID.fromString((String) senderId);
        } else if (senderId instanceof UUID) {
            this.senderId = (UUID) senderId;
        }
    }

    @JsonSetter("recipientId")
    public void setRecipientIdFromString(Object recipientId) {
        if (recipientId instanceof String) {
            this.recipientId = UUID.fromString((String) recipientId);
        } else if (recipientId instanceof UUID) {
            this.recipientId = (UUID) recipientId;
        }
    }

    @JsonSetter("groupId")
    public void setGroupIdFromString(Object groupId) {
        if (groupId instanceof String) {
            this.groupId = UUID.fromString((String) groupId);
        } else if (groupId instanceof UUID) {
            this.groupId = (UUID) groupId;
        }
    }

        @JsonSetter("id")
    public void setIdFromString(Object id) {
        if (id instanceof String) {
            this.id = UUID.fromString((String) id);
        } else if (id instanceof UUID) {
            this.id = (UUID) id;
        }
    }

    public enum MessageType {
        TEXT, FILE, IMAGE, VIDEO, AUDIO, DOCUMENT
    }

    public enum ChatType {
        PRIVATE, GROUP
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FileAttachment {
        private UUID fileId;
        private String originalName;
        private String fileName;
        private Long fileSize;
        private String mimeType;
        private String fileUrl;
        private String category; // document, image, video, etc.
        private String icon;
        private Instant uploadedAt;
        private UUID uploadedBy;
    }
}
