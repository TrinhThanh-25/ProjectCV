package com.trinhthanh.marketplace.catalog.internal.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;
import org.jspecify.annotations.Nullable;

/** One Option of a Product, such as Colour, with its values in order (CONTEXT.md: Option / Option value). */
@Entity
@Table(name = "product_options")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class ProductOption {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private int position;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "option_id", nullable = false, updatable = false)
    @OrderBy("position")
    private List<ProductOptionValue> values = new ArrayList<>();

    private ProductOption(UUID productId, String name, int position, List<String> valueTexts) {
        this.productId = productId;
        this.name = name;
        this.position = position;
        for (int i = 0; i < valueTexts.size(); i++) {
            values.add(new ProductOptionValue(valueTexts.get(i), i));
        }
    }

    public static ProductOption create(UUID productId, String name, int position, List<String> values) {
        return new ProductOption(productId, name, position, values);
    }

    public void rename(String name) {
        this.name = name;
    }

    public void moveTo(int position) {
        this.position = position;
    }

    /** Drops the values with these IDs. */
    public void removeValues(Set<UUID> ids) {
        values.removeIf(value -> ids.contains(value.getId()));
    }

    /**
     * Puts the values in this order: an entry with an ID that is one of this Option's renames that value, one without
     * adds a new value. Call {@link #removeValues} and flush first, so a removed text can be added again.
     */
    public void applyValues(List<@Nullable UUID> ids, List<String> texts) {
        for (int i = 0; i < texts.size(); i++) {
            UUID id = ids.get(i);
            if (id == null) {
                values.add(new ProductOptionValue(texts.get(i), i));
                continue;
            }
            for (ProductOptionValue value : values) {
                if (id.equals(value.getId())) {
                    value.edit(texts.get(i), i);
                }
            }
        }
        values.sort(Comparator.comparingInt(ProductOptionValue::getPosition));
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof ProductOption that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return ProductOption.class.hashCode();
    }
}
