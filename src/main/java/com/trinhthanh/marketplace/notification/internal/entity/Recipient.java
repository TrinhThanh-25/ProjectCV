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

/**
 * Who a User is to write to (CONTEXT.md, Recipient directory): one row per User, projected from {@code user}'s events.
 * Rows are written by the upsert of the repository, so this entity is only read.
 */
@Entity
@Table(schema = "notification", name = "recipients")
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
