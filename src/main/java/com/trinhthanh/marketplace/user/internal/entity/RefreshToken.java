package com.trinhthanh.marketplace.user.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * One refresh token of a Session, known only by its SHA-256 (security.md#refresh-token). A used token stays, so showing
 * it again is recognised as reuse. A Session has one row per rotation, which can be many, so the rows are reached by
 * their own repository and not through a collection on the Session.
 */
@Entity
@Table(schema = "identity", name = "refresh_tokens")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class RefreshToken {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "session_id", nullable = false, updatable = false)
    private UUID sessionId;

    @Column(name = "token_hash", nullable = false, updatable = false)
    private String tokenHash;

    @Column(name = "used_at")
    private @Nullable Instant usedAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    private RefreshToken(UUID sessionId, String tokenHash) {
        this.sessionId = sessionId;
        this.tokenHash = tokenHash;
    }

    public static RefreshToken issue(UUID sessionId, String tokenHash) {
        return new RefreshToken(sessionId, tokenHash);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof RefreshToken that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return RefreshToken.class.hashCode();
    }
}
