package com.trinhthanh.marketplace.identity.internal.entity;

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
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * The Pending email of a User (CONTEXT.md) and the Verification code sent to it. One row per User. Only the keyed hash
 * of the code is kept. The row is written by atomic statements in the repository, never by setters, so concurrent
 * guesses all count.
 */
@Entity
@Table(name = "email_change_codes")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class EmailChangeCode {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** A plain ID: nothing navigates from the code to the User. */
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "pending_email", nullable = false)
    private String pendingEmail;

    @Column(name = "code_hash", nullable = false)
    private String codeHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private int attempts;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    private EmailChangeCode(UUID userId, String pendingEmail, String codeHash, Instant expiresAt) {
        this.userId = userId;
        this.pendingEmail = pendingEmail;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
    }

    /** A code that has not been guessed against yet. */
    public static EmailChangeCode issue(UUID userId, String pendingEmail, String codeHash, Instant expiresAt) {
        return new EmailChangeCode(userId, pendingEmail, codeHash, expiresAt);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof EmailChangeCode that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return EmailChangeCode.class.hashCode();
    }
}
