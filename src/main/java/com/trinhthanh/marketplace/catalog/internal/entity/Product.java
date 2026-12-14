package com.trinhthanh.marketplace.catalog.internal.entity;

import com.trinhthanh.marketplace.catalog.internal.entity.enums.ProductStatus;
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
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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

/** A Shop's Product (CONTEXT.md: Product). It starts {@code HIDDEN}. Every write locks its row first. */
@Entity
@Table(name = "products")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Product {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** A plain ID: the Shop belongs to another module. */
    @Column(name = "shop_id", nullable = false, updatable = false)
    private UUID shopId;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(nullable = false)
    private String name;

    private @Nullable String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProductStatus status;

    @Column(name = "first_published_at")
    private @Nullable Instant firstPublishedAt;

    /** The Image IDs in display order. No foreign key: the Images belong to {@code media}. */
    @ElementCollection
    @CollectionTable(name = "product_images", joinColumns = @JoinColumn(name = "product_id"))
    @OrderColumn(name = "position")
    @Column(name = "image_id", nullable = false)
    private List<UUID> imageIds = new ArrayList<>();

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

    private Product(UUID shopId, String name, @Nullable String description, UUID categoryId, List<UUID> imageIds) {
        this.shopId = shopId;
        this.name = name;
        this.description = description;
        this.categoryId = categoryId;
        this.status = ProductStatus.HIDDEN;
        this.imageIds = new ArrayList<>(imageIds);
    }

    public static Product create(
            UUID shopId, String name, @Nullable String description, UUID categoryId, List<UUID> imageIds) {
        return new Product(shopId, name, description, categoryId, imageIds);
    }

    /** Replaces the editable fields as a whole. */
    public void replace(String name, @Nullable String description, UUID categoryId, List<UUID> imageIds) {
        this.name = name;
        this.description = description;
        this.categoryId = categoryId;
        this.imageIds.clear();
        this.imageIds.addAll(imageIds);
    }

    public void activate() {
        this.status = ProductStatus.ACTIVE;
    }

    public void hide() {
        this.status = ProductStatus.HIDDEN;
    }

    public void archive() {
        this.status = ProductStatus.ARCHIVED;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Product that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Product.class.hashCode();
    }
}
