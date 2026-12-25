package com.trinhthanh.marketplace.storefront.internal.web.buyer.response;

import com.trinhthanh.marketplace.shared.image.ImageResponse;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.storefront.internal.service.ProductPageView;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A Product's public page. It carries no Seller, SKU, quantity or status. {@code categoryPath} is Category IDs, root
 * first: the client names them from {@code GET /api/v1/categories}.
 */
public record ProductPageResponse(
        UUID id,
        String slug,
        String name,
        @Nullable String description,
        List<ImageResponse> images,
        List<UUID> categoryPath,
        List<OptionResponse> options,
        List<VariantResponse> variants,
        Money minPrice,
        Money maxPrice,
        ShopSummary shop,
        @Nullable BigDecimal rating,
        long reviewCount) {

    public ProductPageResponse {
        images = List.copyOf(images);
        categoryPath = List.copyOf(categoryPath);
        options = List.copyOf(options);
        variants = List.copyOf(variants);
    }

    /** An Option and its values. */
    public record OptionResponse(UUID id, String name, List<ValueResponse> values) {

        public OptionResponse {
            values = List.copyOf(values);
        }
    }

    /** One value of an Option. */
    public record ValueResponse(UUID id, String value) {}

    /** A Variant. */
    public record VariantResponse(
            UUID id,
            List<UUID> optionValueIds,
            Money price,
            @Nullable ImageResponse image,
            int available,
            boolean inStock) {

        public VariantResponse {
            optionValueIds = List.copyOf(optionValueIds);
        }
    }

    /** The Shop the Product belongs to. */
    public record ShopSummary(
            UUID id, String slug, String name, @Nullable ImageResponse logo) {}

    public static ProductPageResponse from(ProductPageView view, ImageUrls imageUrls) {
        return new ProductPageResponse(
                view.id(),
                view.slug(),
                view.name(),
                view.description(),
                view.imageIds().stream().map(imageUrls::of).toList(),
                view.categoryPath(),
                view.options().stream()
                        .map(o -> new OptionResponse(
                                o.id(),
                                o.name(),
                                o.values().stream()
                                        .map(v -> new ValueResponse(v.id(), v.value()))
                                        .toList()))
                        .toList(),
                view.variants().stream()
                        .map(v -> new VariantResponse(
                                v.id(),
                                v.optionValueIds(),
                                v.price(),
                                imageUrls.ofNullable(v.imageId()),
                                v.available(),
                                v.available() > 0))
                        .toList(),
                view.minPrice(),
                view.maxPrice(),
                new ShopSummary(
                        view.shopId(), view.shopSlug(), view.shopName(), imageUrls.ofNullable(view.shopLogoImageId())),
                view.rating(),
                view.reviewCount());
    }
}
