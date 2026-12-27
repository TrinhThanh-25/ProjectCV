package com.trinhthanh.marketplace.notification.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * Who a User is to write to (CONTEXT.md, Recipient directory): one row per User, projected from {@code identity}'s events.
 * Rows are written by the repository's insert and update statements, so this entity is only read.
 */
@Entity
@Table(name = "recipients")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Recipient {

    /** The key is the User's ID, a plain UUID: it belongs to another module. */
    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    /** When the event that set the email said it changed; null until a change event is applied. */
    @Column(name = "email_changed_at")
    private @Nullable Instant emailChangedAt;

    @Column(name = "display_name_changed_at")
    private @Nullable Instant displayNameChangedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Recipient that && userId != null && userId.equals(that.userId));
    }

    @Override
    public int hashCode() {
        return Recipient.class.hashCode();
    }
}
