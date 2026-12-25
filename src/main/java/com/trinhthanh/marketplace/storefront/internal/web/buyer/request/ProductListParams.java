package com.trinhthanh.marketplace.storefront.internal.web.buyer.request;

import com.trinhthanh.marketplace.storefront.internal.service.ProductListFilter;
import com.trinhthanh.marketplace.storefront.internal.service.ProductSort;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** The filters and sort of {@code GET /api/v1/products}; {@code cursor} and {@code size} come with the page request. */
public record ProductListParams(
        @Nullable UUID category,

        @DecimalMin(value = "0", message = "must not be negative") @Nullable BigDecimal minPrice,

        @DecimalMin(value = "0", message = "must not be negative") @Nullable BigDecimal maxPrice,

        @Nullable String shop,
        @Nullable Boolean inStock,

        @Pattern(
                regexp = "newest|priceAsc|priceDesc|ratingDesc",
                message = "must be newest, priceAsc, priceDesc or ratingDesc")
        @Nullable String sort) {

    public ProductListFilter filter() {
        return new ProductListFilter(
                category,
                minPrice,
                maxPrice,
                shop,
                Boolean.TRUE.equals(inStock),
                sort == null ? ProductSort.NEWEST : ProductSort.of(sort).orElseThrow());
    }
}
