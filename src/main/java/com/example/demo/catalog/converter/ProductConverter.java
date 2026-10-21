package com.example.demo.catalog.converter;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProductConverter {

    private final ProductVariantConverter productVariantConverter;
    private final CategoryConverter categoryConverter;

    public ProductCardResponse toCardResponse(
        Product product,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Long soldCount,
        Double rating
    ) {
        return ProductCardResponse.builder()
            .id(product.getId())
            .productName(product.getProductName())
            .primaryImageUrl(getPrimaryImageUrl(product))
            .productStatus(product.getProductStatus())
            .minPrice(minPrice)
            .maxPrice(maxPrice)
            .soldCount(soldCount)
            .rating(rating)
            .build();
    }

    public record CardStatistics(
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Long soldCount,
        Double rating
    ) {}

    public List<ProductCardResponse> toCardResponseList(
        List<Product> products,
        Function<Product, CardStatistics> statisticsProvider
    ) {
        return products
            .stream()
            .map(product -> {
                CardStatistics statistics = statisticsProvider.apply(product);
                return toCardResponse(
                    product,
                    statistics.minPrice(),
                    statistics.maxPrice(),
                    statistics.soldCount(),
                    statistics.rating()
                );
            })
            .toList();
    }

    public ProductDetailResponse toDetailResponse(
        Product product,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Long soldCount,
        Double rating,
        Long reviewCount,
        Long availableStock,
        List<ProductVariant> variants,
        ShopSummaryResponse shop
    ) {
        return ProductDetailResponse.builder()
            .id(product.getId())
            .productName(product.getProductName())
            .description(product.getDescription())
            .imageUrls(copyImageUrls(product))
            .primaryImageUrl(getPrimaryImageUrl(product))
            .productStatus(product.getProductStatus())
            .shopId(product.getShop() == null ? null : product.getShop().getId())
            .categoryId(product.getCategory() == null ? null : product.getCategory().getId())
            .minPrice(minPrice)
            .maxPrice(maxPrice)
            .soldCount(soldCount)
            .rating(rating)
            .reviewCount(reviewCount)
            .availableStock(availableStock)
            .variants(productVariantConverter.toResponseList(variants))
            .category(categoryConverter.toResponse(product.getCategory()))
            .shop(shop)
            .build();
    }

    private List<String> copyImageUrls(Product product) {
        return product.getImageUrls() == null ? List.of() : List.copyOf(product.getImageUrls());
    }

    private String getPrimaryImageUrl(Product product) {
        return product.getImageUrls() == null || product.getImageUrls().isEmpty()
            ? null
            : product.getImageUrls().getFirst();
    }
}
