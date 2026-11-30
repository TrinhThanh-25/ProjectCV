package com.trinhthanh.marketplace.user.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * One sign-in by a User on one device (CONTEXT.md: Session). It lasts until it is revoked or has been idle for 30 days.
 * No IP address is kept. Its state changes by conditional UPDATE statements in the repository, so two requests that
 * race (two refreshes with one token) resolve in the database and not in memory.
 */
@Entity
@Table(schema = "identity", name = "sessions")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Session {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** A plain ID: the User's row is in this module, but nothing navigates from a Session to it. */
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "user_agent", updatable = false)
    private @Nullable String userAgent;

    @Column(name = "last_used_at", nullable = false)
    private Instant lastUsedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private @Nullable Instant revokedAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private @Nullable UUID createdBy;

    @LastModifiedBy
    @Column(name = "updated_by")
    private @Nullable UUID updatedBy;

    @Version
    private long version;

    private Session(UUID userId, @Nullable String userAgent, Instant now, Instant expiresAt) {
        this.userId = userId;
        this.userAgent = userAgent;
        this.lastUsedAt = now;
        this.expiresAt = expiresAt;
    }

    /** A Session that starts now and is valid until {@code expiresAt}. */
    public static Session open(UUID userId, @Nullable String userAgent, Instant now, Instant expiresAt) {
        return new Session(userId, userAgent, now, expiresAt);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Session that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Session.class.hashCode();
    }
}
