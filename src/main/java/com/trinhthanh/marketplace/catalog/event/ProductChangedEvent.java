package com.trinhthanh.marketplace.catalog.event;

import com.trinhthanh.marketplace.shared.money.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A snapshot of a Product after a write: every value the storefront shows, whatever changed, for every status. The
 * {@code version} strictly increases with every write to the Product, so a listener applies a snapshot only if it is
 * newer than the one it holds (ADR: projection events are versioned snapshots).
 *
 * @param status the Product's status name ({@code ACTIVE}, {@code HIDDEN} or {@code ARCHIVED})
 * @param categoryPath the Category's ancestor IDs, root first, ending with the Product's own Category
 * @param imageIds the Product's Image IDs in display order
 * @param firstPublishedAt null until the first publication
 * @param options in order, each with its values in order
 * @param variants in creation order
 */
public record ProductChangedEvent(
        UUID productId,
        UUID shopId,
        long version,
        String status,
        String slug,
        String name,
        @Nullable String description,
        List<UUID> categoryPath,
        List<UUID> imageIds,
        @Nullable Instant firstPublishedAt,
        List<OptionEvent> options,
        List<VariantEvent> variants) {

    public ProductChangedEvent {
        categoryPath = List.copyOf(categoryPath);
        imageIds = List.copyOf(imageIds);
        options = List.copyOf(options);
        variants = List.copyOf(variants);
    }

    /** An Option and its values. */
    public record OptionEvent(UUID id, String name, List<ValueEvent> values) {

        public OptionEvent {
            values = List.copyOf(values);
        }
    }

    /** One value of an Option. */
    public record ValueEvent(UUID id, String value) {}

    /** A Variant: the option values it combines, its price and its own Image, if any. */
    public record VariantEvent(
            UUID id,
            List<UUID> optionValueIds,
            Money price,
            @Nullable UUID imageId) {

        public VariantEvent {
            optionValueIds = List.copyOf(optionValueIds);
        }
    }
}
