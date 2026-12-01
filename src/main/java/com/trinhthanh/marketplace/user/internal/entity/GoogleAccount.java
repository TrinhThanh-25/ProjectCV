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
 * The one Google account tied to a User (CONTEXT.md: Linked Google account). It is keyed by the Google {@code sub},
 * which never changes, and not by email. A User has at most one and a Google account is linked to at most one User:
 * two unique constraints decide a race. No Google email is stored.
 */
@Entity
@Table(schema = "identity", name = "google_accounts")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class GoogleAccount {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** A plain ID: the User's row is in this module, but nothing navigates from the link to it. */
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "google_sub", nullable = false, updatable = false)
    private String googleSub;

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

    private GoogleAccount(UUID userId, String googleSub) {
        this.userId = userId;
        this.googleSub = googleSub;
    }

    public static GoogleAccount link(UUID userId, String googleSub) {
        return new GoogleAccount(userId, googleSub);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof GoogleAccount that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return GoogleAccount.class.hashCode();
    }
}
