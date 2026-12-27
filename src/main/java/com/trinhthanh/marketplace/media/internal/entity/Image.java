package com.trinhthanh.marketplace.media.internal.entity;

import com.trinhthanh.marketplace.media.internal.entity.enums.ImageStatus;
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

/**
 * An uploaded picture (CONTEXT.md: Image). It starts {@link ImageStatus#PENDING} when its slot is issued. The declared
 * type and size are what the signed PUT allows, and what Confirm later checks the object against.
 */
@Entity
@Table(name = "images")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Image {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** A plain ID: media never reads the user schema. */
    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ImageStatus status;

    @Column(name = "content_type", nullable = false, updatable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private int sizeBytes;

    /** Null until the Image is confirmed. */
    private @Nullable Integer width;

    /** Null until the Image is confirmed. */
    private @Nullable Integer height;

    @Column(name = "confirmed_at")
    private @Nullable Instant confirmedAt;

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

    private Image(UUID ownerId, String contentType, int sizeBytes) {
        this.ownerId = ownerId;
        this.status = ImageStatus.PENDING;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
    }

    /** A new PENDING Image for a slot the owner asked for. */
    public static Image pending(UUID ownerId, String contentType, int sizeBytes) {
        return new Image(ownerId, contentType, sizeBytes);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Image that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Image.class.hashCode();
    }
}
