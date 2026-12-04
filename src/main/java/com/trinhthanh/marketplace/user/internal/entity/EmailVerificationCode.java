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
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * The Verification code a User was last sent (CONTEXT.md). One row per User. Only the keyed hash of the code is kept.
 * The attempt count changes by an atomic UPDATE in the repository, never by a setter, so concurrent guesses all count.
 */
@Entity
@Table(schema = "identity", name = "email_verification_codes")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class EmailVerificationCode {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** A plain ID: nothing navigates from the code to the User. */
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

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

    private EmailVerificationCode(UUID userId, String codeHash, Instant expiresAt) {
        this.userId = userId;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
    }

    /** A code that has not been guessed against yet. */
    public static EmailVerificationCode issue(UUID userId, String codeHash, Instant expiresAt) {
        return new EmailVerificationCode(userId, codeHash, expiresAt);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof EmailVerificationCode that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return EmailVerificationCode.class.hashCode();
    }
}
