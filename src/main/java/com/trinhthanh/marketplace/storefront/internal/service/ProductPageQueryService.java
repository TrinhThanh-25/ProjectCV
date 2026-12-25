package com.trinhthanh.marketplace.storefront.internal.service;

import com.trinhthanh.marketplace.shared.error.ResourceNotFoundException;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.storefront.exception.StorefrontErrorCode;
import com.trinhthanh.marketplace.storefront.internal.repository.ProductPageRepository;
import com.trinhthanh.marketplace.storefront.internal.repository.ProductPageRepository.ProductRow;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The Product page. An unknown Slug and a Product that is not visible answer the same 404. */
@Service
public class ProductPageQueryService {

    private final ProductPageRepository pages;

    ProductPageQueryService(ProductPageRepository pages) {
        this.pages = pages;
    }

    @Transactional(readOnly = true)
    public ProductPageView bySlug(String slug) {
        ProductRow product = pages.visibleBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException(StorefrontErrorCode.STOREFRONT_PRODUCT_NOT_FOUND));
        Map<UUID, List<ProductPageView.Value>> valuesOf = new LinkedHashMap<>();
        pages.values(product.id())
                .forEach(v -> valuesOf.computeIfAbsent(v.optionId(), id -> new java.util.ArrayList<>())
                        .add(new ProductPageView.Value(v.id(), v.value())));
        List<ProductPageView.Option> options = pages.options(product.id()).stream()
                .map(o -> new ProductPageView.Option(o.id(), o.name(), valuesOf.getOrDefault(o.id(), List.of())))
                .toList();
        List<ProductPageView.Variant> variants = pages.variants(product.id()).stream()
                .map(v -> new ProductPageView.Variant(
                        v.id(),
                        v.optionValueIds(),
                        Money.of(v.price().toPlainString(), v.currency()),
                        v.imageId(),
                        v.available()))
                .toList();
        // An active Product always has a Variant: publishing needs one and a published Product's Variants never go.
        Money min = variants.stream()
                .map(ProductPageView.Variant::price)
                .min(Comparator.naturalOrder())
                .orElseThrow(() -> new ResourceNotFoundException(StorefrontErrorCode.STOREFRONT_PRODUCT_NOT_FOUND));
        Money max = variants.stream()
                .map(ProductPageView.Variant::price)
                .max(Comparator.naturalOrder())
                .orElse(min);
        return new ProductPageView(
                product.id(),
                product.slug(),
                product.name(),
                product.description(),
                product.imageIds(),
                product.categoryPath(),
                options,
                variants,
                min,
                max,
                product.shopId(),
                product.shopSlug(),
                product.shopName(),
                product.shopLogoImageId(),
                product.rating(),
                product.reviewCount());
    }
}
