package com.example.demo.catalog.converter;

import static com.example.demo.testdata.catalog.ProductTestData.product;
import static com.example.demo.testdata.catalog.ProductTestData.variant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.example.demo.catalog.converter.ProductConverter.CardStatistics;
import com.example.demo.catalog.dto.response.CategoryResponse;
import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.Category;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductConverterTest {

    @Mock
    private ProductVariantConverter productVariantConverter;

    @Mock
    private CategoryConverter categoryConverter;

    @InjectMocks
    private ProductConverter converter;

    @Test
    void toCardResponse_shouldMapIdentityFirstImageAndSuppliedStatistics() {
        Product product = product();
        product.setImageUrls(List.of("first", "second"));

        ProductCardResponse result = converter.toCardResponse(
            product,
            BigDecimal.ONE,
            BigDecimal.TEN,
            5L,
            4.0
        );

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                ProductCardResponse.builder()
                    .id(3L)
                    .productName("Demo product")
                    .productStatus(ProductStatus.ACTIVE)
                    .primaryImageUrl("first")
                    .minPrice(BigDecimal.ONE)
                    .maxPrice(BigDecimal.TEN)
                    .soldCount(5L)
                    .rating(4.0)
                    .build()
            );
    }

    @ParameterizedTest(name = "images={0}")
    @NullAndEmptySource
    void toCardResponse_shouldOmitPrimaryImage_whenImagesAreMissingOrEmpty(List<String> images) {
        Product product = product();
        product.setImageUrls(images);

        assertThat(
            converter.toCardResponse(product, null, null, null, null).getPrimaryImageUrl()
        ).isNull();
    }

    @Test
    void toCardResponseList_shouldAssociateStatisticsWithEachProductInInputOrder() {
        Product first = product();
        first.setId(9L);
        first.setProductName("First");
        first.setImageUrls(List.of("first"));
        Product second = product();
        second.setId(2L);
        second.setProductName("Second");
        second.setImageUrls(List.of());
        Map<Long, CardStatistics> statistics = Map.of(
            9L,
            new CardStatistics(BigDecimal.ONE, BigDecimal.TEN, 5L, 4.0),
            2L,
            new CardStatistics(null, null, 0L, null)
        );

        List<ProductCardResponse> result = converter.toCardResponseList(List.of(first, second), p ->
            statistics.get(p.getId())
        );

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                List.of(
                    ProductCardResponse.builder()
                        .id(9L)
                        .productName("First")
                        .primaryImageUrl("first")
                        .productStatus(ProductStatus.ACTIVE)
                        .minPrice(BigDecimal.ONE)
                        .maxPrice(BigDecimal.TEN)
                        .soldCount(5L)
                        .rating(4.0)
                        .build(),
                    ProductCardResponse.builder()
                        .id(2L)
                        .productName("Second")
                        .productStatus(ProductStatus.ACTIVE)
                        .soldCount(0L)
                        .build()
                )
            );
    }

    @Test
    void toCardResponseList_shouldReturnEmptyList_whenInputIsEmpty() {
        assertThat(
            converter.toCardResponseList(List.of(), p -> {
                throw new AssertionError("Empty input must not request statistics");
            })
        ).isEmpty();
    }

    @Test
    void toDetailResponse_shouldMapAllFieldsAndCopyImages() {
        Product product = product();
        product.setDescription("Description");
        Category category = new Category();
        category.setId(6L);
        product.setCategory(category);
        ArrayList<String> images = new ArrayList<>(List.of("first", "second"));
        product.setImageUrls(images);
        List<ProductVariant> variants = List.of(variant());
        List<ProductVariantResponse> variantResponses = List.of(
            ProductVariantResponse.builder().id(4L).sku("SKU").build()
        );
        CategoryResponse categoryResponse = new CategoryResponse();
        categoryResponse.setId(6L);
        ShopSummaryResponse shop = new ShopSummaryResponse();
        shop.setId(2L);
        when(productVariantConverter.toResponseList(variants)).thenReturn(variantResponses);
        when(categoryConverter.toResponse(category)).thenReturn(categoryResponse);

        ProductDetailResponse result = converter.toDetailResponse(
            product,
            BigDecimal.ONE,
            BigDecimal.TEN,
            2L,
            4.0,
            1L,
            8L,
            variants,
            shop
        );

        assertThat(result)
            .usingRecursiveComparison()
            .isEqualTo(
                ProductDetailResponse.builder()
                    .id(3L)
                    .productName("Demo product")
                    .description("Description")
                    .imageUrls(List.of("first", "second"))
                    .primaryImageUrl("first")
                    .productStatus(ProductStatus.ACTIVE)
                    .shopId(2L)
                    .categoryId(6L)
                    .minPrice(BigDecimal.ONE)
                    .maxPrice(BigDecimal.TEN)
                    .soldCount(2L)
                    .rating(4.0)
                    .reviewCount(1L)
                    .availableStock(8L)
                    .variants(variantResponses)
                    .category(categoryResponse)
                    .shop(shop)
                    .build()
            );

        images.add("later");

        assertThat(result.getImageUrls()).containsExactly("first", "second");
    }

    @ParameterizedTest(name = "images={0}")
    @NullAndEmptySource
    void toDetailResponse_shouldDefaultImagesAndOmitShopId_whenImagesAndShopAreMissing(
        List<String> images
    ) {
        Product product = product();
        product.setImageUrls(images);
        product.setShop(null);
        Category category = new Category();
        product.setCategory(category);
        when(productVariantConverter.toResponseList(List.of())).thenReturn(List.of());
        when(categoryConverter.toResponse(category)).thenReturn(new CategoryResponse());

        ProductDetailResponse result = converter.toDetailResponse(
            product,
            null,
            null,
            null,
            null,
            null,
            null,
            List.of(),
            null
        );

        assertThat(result.getImageUrls()).isEmpty();
        assertThat(result.getPrimaryImageUrl()).isNull();
        assertThat(result.getShopId()).isNull();
        assertThat(result.getShop()).isNull();
        assertThat(result.getVariants()).isEmpty();
        assertThat(result.getMinPrice()).isNull();
        assertThat(result.getMaxPrice()).isNull();
        assertThat(result.getSoldCount()).isNull();
        assertThat(result.getRating()).isNull();
        assertThat(result.getReviewCount()).isNull();
        assertThat(result.getAvailableStock()).isNull();
    }
}
