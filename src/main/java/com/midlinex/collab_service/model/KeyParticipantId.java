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
public class KeyParticipantId implements Serializable {
    private static final long serialVersionUID = -1596708660244728256L;
    @NotNull
    @Column(name = "key_id", nullable = false)
    private UUID keyId;

    @NotNull
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) return false;
        KeyParticipantId entity = (KeyParticipantId) o;
        return Objects.equals(this.keyId, entity.keyId) &&
                Objects.equals(this.userId, entity.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(keyId, userId);
    }

}