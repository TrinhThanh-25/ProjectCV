package com.trinhthanh.marketplace.identity.internal.entity;

import com.trinhthanh.marketplace.identity.api.Role;
import com.trinhthanh.marketplace.identity.exception.IdentityErrorCode;
import com.trinhthanh.marketplace.identity.internal.entity.enums.AccountStatus;
import com.trinhthanh.marketplace.shared.error.DomainException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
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
 * One account (CONTEXT.md: User). The email is stored trimmed and in lower case, and is unique. The password is kept
 * only as an Argon2id hash. The lockout columns change by atomic UPDATE statements in the repository, never by setters
 * on a loaded entity, so concurrent failed logins cannot undercount. The status and the Suspension fields change the
 * same way.
 */
@Entity
@Table(name = "users")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class User {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private String email;

    /** Null for a User who signed up with Google and has not set a password (CONTEXT.md: Google sign-in). */
    @Column(name = "password_hash")
    private @Nullable String passwordHash;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    /** The ID of the Image used as the Avatar, or null. Checked through {@code media} by {@code user} before it is stored. */
    @Column(name = "avatar_image_id")
    private @Nullable UUID avatarImageId;

    @Getter(AccessLevel.NONE)
    @ElementCollection
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "role", nullable = false)
    @Enumerated(EnumType.STRING)
    private Set<Role> roles = EnumSet.noneOf(Role.class);

    @Column(name = "failed_login_count", nullable = false)
    private int failedLoginCount;

    @Column(name = "locked_until")
    private @Nullable Instant lockedUntil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountStatus status = AccountStatus.ACTIVE;

    /** Set once the User proves they own the email. It changes by an UPDATE in the repository, like the status. */
    @Column(name = "email_verified_at")
    private @Nullable Instant emailVerifiedAt;

    @Column(name = "suspended_at")
    private @Nullable Instant suspendedAt;

    @Column(name = "suspension_reason")
    private @Nullable String suspensionReason;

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

    private User(String email, @Nullable String passwordHash, String displayName, Set<Role> roles) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.roles = EnumSet.copyOf(roles);
    }

    /** A new account. The email must already be normalised, and the password already hashed. */
    public static User register(String email, String passwordHash, String displayName) {
        return new User(email, passwordHash, displayName, EnumSet.of(Role.BUYER));
    }

    /**
     * A new account from Google sign-in: no password, and an email Google has already verified. The email must already
     * be normalised.
     */
    public static User registerWithGoogle(String email, String displayName, Instant verifiedAt) {
        User user = new User(email, null, displayName, EnumSet.of(Role.BUYER));
        user.emailVerifiedAt = verifiedAt;
        return user;
    }

    public boolean hasPassword() {
        return passwordHash != null;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public boolean isSuspended() {
        return status == AccountStatus.SUSPENDED;
    }

    /**
     * Refuses a suspended User on the row as loaded, before any lock: a fast path that the locked check backs up.
     *
     * @throws DomainException {@code IDENTITY_ACCOUNT_SUSPENDED} (403)
     */
    public void requireNotSuspended() {
        if (isSuspended()) {
            throw new DomainException(IdentityErrorCode.IDENTITY_ACCOUNT_SUSPENDED);
        }
    }

    public Set<Role> roles() {
        return Set.copyOf(roles);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof User that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return User.class.hashCode();
    }
}
