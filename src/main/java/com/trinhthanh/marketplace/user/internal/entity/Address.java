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
 * A place a User wants purchases sent (CONTEXT.md: Address): a recipient name, a phone number and one free-text line.
 * The fields are stored trimmed and as validated. Its personal data is never logged, so this class has no
 * {@code toString}.
 */
@Entity
@Table(schema = "identity", name = "addresses")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Address {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** A plain ID: nothing navigates from an Address to its User. */
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "recipient_name", nullable = false)
    private String recipientName;

    @Column(nullable = false)
    private String phone;

    @Column(nullable = false)
    private String line;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault;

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

    private Address(UUID userId, String recipientName, String phone, String line, boolean isDefault) {
        this.userId = userId;
        this.recipientName = recipientName;
        this.phone = phone;
        this.line = line;
        this.isDefault = isDefault;
    }

    public static Address create(UUID userId, String recipientName, String phone, String line, boolean isDefault) {
        return new Address(userId, recipientName, phone, line, isDefault);
    }

    /** Replaces the three fields. The Default address role is not touched. */
    public void replaceDetails(String recipientName, String phone, String line) {
        this.recipientName = recipientName;
        this.phone = phone;
        this.line = line;
    }

    /** Gives this Address the Default address role. */
    public void makeDefault() {
        this.isDefault = true;
    }

    /** Takes the Default address role away. */
    public void clearDefault() {
        this.isDefault = false;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Address that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Address.class.hashCode();
    }
}
