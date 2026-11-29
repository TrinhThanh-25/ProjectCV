package com.example.demo.catalog.service;

import static com.example.demo.testdata.catalog.ProductTestData.product;
import static com.example.demo.testdata.catalog.ProductTestData.variant;
import static com.example.demo.testdata.catalog.ProductTestData.variantWithPrice;
import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.common.PaginationTestData.page;
import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.common.StatisticsTestData.ratingStatistics;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.catalog.converter.CategoryConverter;
import com.example.demo.catalog.converter.ProductConverter;
import com.example.demo.catalog.converter.ProductVariantConverter;
import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.Category;
import com.example.demo.catalog.entity.Product;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.catalog.service.impl.ProductServiceImpl;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.engagement.service.ReviewStatisticsService;
import com.example.demo.order.service.OrderItemService;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.service.ShopService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.Test;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Mock;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    ProductRepository productRepository;

    @Mock
    ProductVariantService productVariantService;

    @Mock
    ReviewStatisticsService reviewStatisticsService;

    @Mock
    OrderItemService orderItemService;

    @Mock
    ShopService shopService;

    private ProductServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProductServiceImpl(
            productRepository,
            productVariantService,
            reviewStatisticsService,
            orderItemService,
            new ProductConverter(new ProductVariantConverter(), new CategoryConverter()),
            shopService
        );
    }

    @Test
    void getProductsForShop_shouldReturnProducts_whenShopExists() {
        when(
            productRepository.findByProductStatusAndShopShopStatusAndShopId(
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE,
                2L,
                pageable()
            )
        ).thenReturn(page(List.of(product())));

        assertThat(service.getProductsForShop(2L, pageable()).content()).hasSize(1);

        verify(shopService).getShopEntity(2L);
    }

    @Test
    void getProductsForShop_shouldThrowNotFound_whenShopDoesNotExist() {
        when(shopService.getShopEntity(2L)).thenThrow(new ResourceNotFoundException("Shop"));

        assertThrows(ResourceNotFoundException.class, () -> service.getProductsForShop(2L, pageable()));

        verifyNoInteractions(productRepository);
    }

    @Test
    void getProductCard_shouldCalculatePriceRangeAndIncludeStatistics_whenSomeVariantPricesAreNull() {
        Product product = product();
        ProductVariant low = variantWithPrice(money("20"));
        ProductVariant high = variantWithPrice(money("99"));
        ProductVariant missing = variantWithPrice(null);
        when(productVariantService.getProductVariantEntitiesForProducts(List.of(3L))).thenReturn(
            List.of(high, missing, low)
        );
        when(orderItemService.getSoldQuantitiesForProducts(List.of(3L))).thenReturn(Map.of(3L, 12L));
        when(reviewStatisticsService.getProductStatistics(List.of(3L))).thenReturn(Map.of(3L, ratingStatistics(3L, 4.5, 1L)));
        ProductCardResponse response = service.getProductCard(product);

        assertThat(response.getMinPrice()).isEqualByComparingTo("20");
        assertThat(response.getMaxPrice()).isEqualByComparingTo("99");
        assertThat(response.getSoldCount()).isEqualTo(12L);
        assertThat(response.getRating()).isEqualTo(4.5);
    }

    @Test
    void getProductCard_shouldDefaultPricesToZero_whenProductHasNoVariants() {
        ProductCardResponse response = service.getProductCard(product());

        assertThat(response.getMinPrice()).isEqualTo(BigDecimal.ZERO);
        assertThat(response.getMaxPrice()).isEqualTo(BigDecimal.ZERO);
    }

    @Test
    void getProductEntity_shouldThrowNotFound_whenProductIsMissingOrInactive() {
        assertThrows(ResourceNotFoundException.class, () -> service.getProductEntity(3L));

        verifyNoInteractions(productVariantService, reviewStatisticsService, orderItemService);
    }

    @Test
    void getProducts_shouldReturnOnlyActiveProducts() {
        when(
            productRepository.findByProductStatusAndShopShopStatus(
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE,
                pageable()
            )
        ).thenReturn(page(List.of(product())));

        assertThat(service.getProducts(pageable()).content()).hasSize(1);
    }

    @Test
    void getProduct_shouldThrowNotFound_whenProductIsMissingOrInactive() {
        assertThrows(ResourceNotFoundException.class, () -> service.getProduct(3L));

        verifyNoInteractions(productVariantService, reviewStatisticsService, orderItemService);
    }

    @Test
    void getProduct_shouldIncludeCategoryShopAndTotalAvailableStock() {
        Product product = product();
        Category category = new Category();
        category.setId(10L);
        product.setCategory(category);
        when(
            productRepository.findDetailByIdAndProductStatusAndShopShopStatus(
                3L,
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
        ).thenReturn(Optional.of(product));
        ProductVariant variant = variant();
        when(productVariantService.getProductVariantEntities(3L)).thenReturn(List.of(variant));
        when(productVariantService.getAvailableStock(variant)).thenReturn(8);
        when(reviewStatisticsService.getProductStatistics(List.of(3L)))
            .thenReturn(Map.of(3L, ratingStatistics(3L, 4.5, 2L)));
        ShopSummaryResponse summary = new ShopSummaryResponse();
        when(shopService.getShopSummary(product.getShop())).thenReturn(summary);
        ProductDetailResponse response = service.getProduct(3L);

        assertThat(response.getAvailableStock()).isEqualTo(8L);
        assertThat(response.getCategoryId()).isEqualTo(10L);
        assertThat(response.getShop()).isSameAs(summary);
        assertThat(response.getVariants()).hasSize(1);
        assertThat(response.getRating()).isEqualTo(4.5);
        assertThat(response.getReviewCount()).isEqualTo(2L);
    }

    @Test
    void getProductCards_shouldPreserveOrderAndUseStatisticsOfEachProduct() {
        Product first = product();
        Product second = product();
        second.setId(30L);
        ProductVariant firstVariant = variantWithPrice(money("20"));
        ProductVariant secondVariant = variantWithPrice(money("90"));
        firstVariant.setProduct(first);
        secondVariant.setProduct(second);
        when(productVariantService.getProductVariantEntitiesForProducts(List.of(30L, 3L)))
            .thenReturn(List.of(firstVariant, secondVariant));
        when(orderItemService.getSoldQuantitiesForProducts(List.of(30L, 3L)))
            .thenReturn(Map.of(3L, 12L, 30L, 7L));
        when(reviewStatisticsService.getProductStatistics(List.of(30L, 3L)))
            .thenReturn(Map.of(3L, ratingStatistics(3L, 4.5, 1L), 30L, ratingStatistics(30L, 3.0, 1L)));
        List<ProductCardResponse> responses = service.getProductCards(List.of(second, first));

        assertThat(responses).extracting(ProductCardResponse::getId).containsExactly(30L, 3L);
        assertThat(responses.getFirst().getMinPrice()).isEqualByComparingTo("90");
        assertThat(responses.getFirst().getMaxPrice()).isEqualByComparingTo("90");
        assertThat(responses.getFirst().getSoldCount()).isEqualTo(7L);
        assertThat(responses.getFirst().getRating()).isEqualTo(3.0);
        assertThat(responses.getLast().getMinPrice()).isEqualByComparingTo("20");
        assertThat(responses.getLast().getMaxPrice()).isEqualByComparingTo("20");
        assertThat(responses.getLast().getSoldCount()).isEqualTo(12L);
        assertThat(responses.getLast().getRating()).isEqualTo(4.5);
    }

    @Test
    void getProductCards_shouldReturnEmptyList_whenProductsAreEmpty() {
        assertThat(service.getProductCards(List.of())).isEmpty();

        verifyNoInteractions(productVariantService, orderItemService, reviewStatisticsService);
    }

    @Test
    void getProductVariants_shouldRequireExistingProduct() {
        when(
            productRepository.findByIdAndProductStatusAndShopShopStatus(
                3L,
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
        ).thenReturn(Optional.of(product()));
        List<ProductVariantResponse> response = List.of(new ProductVariantResponse());
        when(productVariantService.getProductVariants(3L)).thenReturn(response);

        assertThat(service.getProductVariants(3L)).isSameAs(response);
    }
}
