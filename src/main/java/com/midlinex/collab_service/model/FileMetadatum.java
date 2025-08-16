package com.midlinex.collab_service.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "file_metadata", schema = "public")
public class FileMetadatum {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private UUID id;

    @Size(max = 500)
    @NotNull
    @Column(name = "original_filename", nullable = false, length = 500)
    private String originalFilename;

    @Size(max = 500)
    @NotNull
    @Column(name = "stored_filename", nullable = false, length = 500)
    private String storedFilename;

    @NotNull
    @Column(name = "file_size", nullable = false)
    private Long fileSize;

    @Size(max = 255)
    @NotNull
    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Size(max = 1000)
    @NotNull
    @Column(name = "file_url", nullable = false, length = 1000)
    private String fileUrl;

    @Size(max = 255)
    @NotNull
    @Column(name = "bucket_name", nullable = false)
    private String bucketName;

    @Size(max = 1000)
    @NotNull
    @Column(name = "object_key", nullable = false, length = 1000)
    private String objectKey;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.RESTRICT)
    @JoinColumn(name = "uploaded_by", nullable = false)
    private User uploadedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.SET_NULL)
    @JoinColumn(name = "private_message_id")
    private PrivateChatMessage privateMessage;

    @ManyToOne(fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.SET_NULL)
    @JoinColumn(name = "group_message_id")
    private GroupChatMessage groupMessage;

    @NotNull
    @ColumnDefault("false")
    @Column(name = "is_encrypted", nullable = false)
    private Boolean isEncrypted = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.SET_NULL)
    @JoinColumn(name = "encryption_key_id")
    private EncryptionKey encryptionKey;

    @NotNull
    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

}