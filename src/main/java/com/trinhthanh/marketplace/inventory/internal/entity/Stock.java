package com.trinhthanh.marketplace.inventory.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** The Stock of one Variant (CONTEXT.md: Stock). Written only by conditional statements, never by loading it. */
@Entity
@Table(name = "stocks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Stock {

    @Id
    @Column(name = "variant_id")
    private UUID variantId;

    private int available;

    private int reserved;

    /** Counts the writes; every statement increments it. Never set from here. */
    private long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Stock that && variantId != null && variantId.equals(that.variantId));
    }

    @Override
    public int hashCode() {
        return Stock.class.hashCode();
    }
}
