package com.midlinex.collab_service.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.Hibernate;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Getter
@Setter
@Embeddable
public class MessageRecipientId implements Serializable {
    private static final long serialVersionUID = 6268588759169820447L;
    @NotNull
    @Column(name = "message_id", nullable = false)
    private UUID messageId;

    @NotNull
    @Column(name = "recipient_id", nullable = false)
    private UUID recipientId;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) return false;
        MessageRecipientId entity = (MessageRecipientId) o;
        return Objects.equals(this.messageId, entity.messageId) &&
                Objects.equals(this.recipientId, entity.recipientId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(messageId, recipientId);
    }

}