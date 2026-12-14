package com.trinhthanh.marketplace.shop.internal.entity;

import com.trinhthanh.marketplace.shop.internal.entity.enums.ShopStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/** A Seller's Shop (CONTEXT.md: Shop). One per owner. The slug is set once and never changes. */
@Entity
@Table(name = "shops")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Shop {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** A plain ID: nothing navigates from a Shop to its owner. */
    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, updatable = false)
    private String slug;

    private @Nullable String description;

    @Column(name = "address_line", nullable = false)
    private String addressLine;

    @Column(name = "logo_image_id")
    private @Nullable UUID logoImageId;

    @Column(name = "banner_image_id")
    private @Nullable UUID bannerImageId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ShopStatus status;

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

    private Shop(
            UUID ownerId,
            String name,
            String slug,
            @Nullable String description,
            String addressLine,
            @Nullable UUID logoImageId,
            @Nullable UUID bannerImageId) {
        this.ownerId = ownerId;
        this.name = name;
        this.slug = slug;
        this.description = description;
        this.addressLine = addressLine;
        this.logoImageId = logoImageId;
        this.bannerImageId = bannerImageId;
        this.status = ShopStatus.ACTIVE;
    }

    public static Shop create(
            UUID ownerId,
            String name,
            String slug,
            @Nullable String description,
            String addressLine,
            @Nullable UUID logoImageId,
            @Nullable UUID bannerImageId) {
        return new Shop(ownerId, name, slug, description, addressLine, logoImageId, bannerImageId);
    }

    /** Replaces the profile. The slug stays. */
    public void replaceProfile(
            String name,
            @Nullable String description,
            String addressLine,
            @Nullable UUID logoImageId,
            @Nullable UUID bannerImageId) {
        this.name = name;
        this.description = description;
        this.addressLine = addressLine;
        this.logoImageId = logoImageId;
        this.bannerImageId = bannerImageId;
    }

    /** Shop deactivation and reactivation: allowed from either state, so no guard. */
    public void setActive(boolean active) {
        this.status = active ? ShopStatus.ACTIVE : ShopStatus.INACTIVE;
    }

    public boolean isActive() {
        return status == ShopStatus.ACTIVE;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Shop that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Shop.class.hashCode();
    }
}
