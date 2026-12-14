package com.trinhthanh.marketplace.catalog.internal.entity;

import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shared.money.MoneyColumns;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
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

/** One sellable combination of a Product's Option values, with its SKU and price (CONTEXT.md: Variant). */
@Entity
@Table(name = "variants")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Variant {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    /** Copied from the Product, so the SKU is unique per Shop in one index. */
    @Column(name = "shop_id", nullable = false, updatable = false)
    private UUID shopId;

    @Column(nullable = false)
    private String sku;

    @Embedded
    @AttributeOverride(
            name = "amount",
            column = @Column(name = "price_amount", nullable = false, precision = 19, scale = 2))
    @AttributeOverride(name = "currency", column = @Column(name = "price_currency", nullable = false, length = 3))
    private MoneyColumns price;

    /** The Variant's own Image: independent of the Product's Images, and no foreign key (the Image belongs to media). */
    @Column(name = "image_id")
    private @Nullable UUID imageId;

    /** The option value IDs sorted and joined with {@code ,}: empty for a Product with no Options. */
    @Column(name = "combination_key", nullable = false, updatable = false)
    private String combinationKey;

    @ElementCollection
    @CollectionTable(name = "variant_option_values", joinColumns = @JoinColumn(name = "variant_id"))
    @Column(name = "option_value_id", nullable = false)
    private Set<UUID> optionValueIds = new HashSet<>();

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

    private Variant(
            UUID productId,
            UUID shopId,
            String sku,
            Money price,
            @Nullable UUID imageId,
            String combinationKey,
            Collection<UUID> optionValueIds) {
        this.productId = productId;
        this.shopId = shopId;
        this.sku = sku;
        this.price = MoneyColumns.of(price);
        this.imageId = imageId;
        this.combinationKey = combinationKey;
        this.optionValueIds = new HashSet<>(optionValueIds);
    }

    public static Variant create(
            UUID productId,
            UUID shopId,
            String sku,
            Money price,
            @Nullable UUID imageId,
            String combinationKey,
            Collection<UUID> optionValueIds) {
        return new Variant(productId, shopId, sku, price, imageId, combinationKey, optionValueIds);
    }

    public Money getPrice() {
        return price.toMoney();
    }

    /** Replaces the editable fields. The combination never changes: a different one is a new Variant. */
    public void replace(String sku, Money price, @Nullable UUID imageId) {
        this.sku = sku;
        this.price = MoneyColumns.of(price);
        this.imageId = imageId;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Variant that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Variant.class.hashCode();
    }
}
