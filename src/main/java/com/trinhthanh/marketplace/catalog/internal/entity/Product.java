package com.trinhthanh.marketplace.catalog.internal.entity;

import com.trinhthanh.marketplace.catalog.exception.CatalogErrorCode;
import com.trinhthanh.marketplace.catalog.internal.entity.enums.ProductStatus;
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

    /** The public address, set once at creation: a rename never changes it. */
    @Column(nullable = false, updatable = false)
    private String slug;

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

    private Product(
            UUID shopId, String name, String slug, @Nullable String description, UUID categoryId, List<UUID> imageIds) {
        this.shopId = shopId;
        this.name = name;
        this.slug = slug;
        this.description = description;
        this.categoryId = categoryId;
        this.status = ProductStatus.HIDDEN;
        this.imageIds = new ArrayList<>(imageIds);
    }

    public static Product create(
            UUID shopId, String name, String slug, @Nullable String description, UUID categoryId, List<UUID> imageIds) {
        return new Product(shopId, name, slug, description, categoryId, imageIds);
    }

    /** Replaces the editable fields as a whole. */
    public void replace(String name, @Nullable String description, UUID categoryId, List<UUID> imageIds) {
        this.name = name;
        this.description = description;
        this.categoryId = categoryId;
        this.imageIds.clear();
        this.imageIds.addAll(imageIds);
    }

    /** Refuses an archived Product (409). */
    public Product requireNotArchived() {
        if (status == ProductStatus.ARCHIVED) {
            throw new DomainException(CatalogErrorCode.CATALOG_PRODUCT_ARCHIVED);
        }
        return this;
    }

    /** An {@code ACTIVE} Product always has an Image, so a replacement may not leave it with none. */
    public void requireImagesFor(List<UUID> newImageIds) {
        if (status == ProductStatus.ACTIVE && newImageIds.isEmpty()) {
            throw new DomainException(CatalogErrorCode.CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE);
        }
    }

    /**
     * Publishes the Product: false when already {@code ACTIVE}, so nothing changed; otherwise refuses with what is
     * missing, or sets the first publication time if there is none, goes {@code ACTIVE} and returns true.
     */
    public boolean publish(boolean hasVariant, boolean shopActive, Instant now) {
        if (status == ProductStatus.ACTIVE) {
            return false;
        }
        if (!hasVariant) {
            throw notPublishable("add a Variant");
        }
        if (imageIds.isEmpty()) {
            throw notPublishable("add an Image");
        }
        if (!shopActive) {
            throw notPublishable("reactivate the Shop");
        }
        if (firstPublishedAt == null) {
            firstPublishedAt = now;
        }
        this.status = ProductStatus.ACTIVE;
        return true;
    }

    /** A Variant may go only while the Product has never been published. */
    public void requireVariantDeletable() {
        if (firstPublishedAt != null) {
            throw new DomainException(CatalogErrorCode.CATALOG_VARIANT_PUBLISHED);
        }
    }

    /** Options may change only while the Product has no Variant. */
    public void requireOptionsEditable(boolean hasVariant) {
        if (hasVariant) {
            throw new DomainException(CatalogErrorCode.CATALOG_OPTIONS_LOCKED);
        }
    }

    private static DomainException notPublishable(String todo) {
        return new DomainException(
                CatalogErrorCode.CATALOG_PRODUCT_NOT_PUBLISHABLE,
                "The Product cannot be published: " + todo + " first.");
    }

    /** Hides an {@code ACTIVE} Product; false when it was not, so nothing changed. */
    public boolean hide() {
        if (status != ProductStatus.ACTIVE) {
            return false;
        }
        this.status = ProductStatus.HIDDEN;
        return true;
    }

    /** Archives the Product; false when it already was. */
    public boolean archive() {
        if (status == ProductStatus.ARCHIVED) {
            return false;
        }
        this.status = ProductStatus.ARCHIVED;
        return true;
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
