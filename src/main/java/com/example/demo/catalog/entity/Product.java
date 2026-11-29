package com.example.demo.catalog.entity;

import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.shop.entity.Shop;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "products")
@Getter
@Setter
public class Product {

    @Column(name = "first_published_at")
    private java.time.Instant firstPublishedAt;

    @Column(name = "publication_history_unknown", nullable = false)
    private boolean publicationHistoryUnknown;

    @jakarta.persistence.PrePersist
    @jakarta.persistence.PreUpdate
    private void recordFirstPublication() {
        if (!publicationHistoryUnknown && firstPublishedAt == null && productStatus == ProductStatus.ACTIVE) {
            firstPublishedAt = java.time.Instant.now();
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Column(name = "product_name")
    @NotBlank
    @Size(max = 255)
    private String productName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_status")
    @NotNull
    private ProductStatus productStatus;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "product_images",
        joinColumns = @JoinColumn(name = "product_id"),
        inverseJoinColumns = @JoinColumn(name = "image_upload_id")
    )
    @OrderColumn(name = "display_order")
    private List<@NotNull ImageUpload> images;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false)
    @NotNull
    private Shop shop;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    @NotNull
    private Category category;

    @OneToMany(mappedBy = "product", fetch = FetchType.LAZY)
    @NotEmpty
    private List<ProductVariant> variants;

    @OneToMany(mappedBy = "product", fetch = FetchType.LAZY)
    private List<Wishlist> wishlistItems;
}
