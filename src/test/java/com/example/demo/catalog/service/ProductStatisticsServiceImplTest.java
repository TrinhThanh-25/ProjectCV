package com.example.demo.catalog.service;

import static com.example.demo.testdata.common.StatisticsTestData.entityCount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.catalog.service.impl.ProductStatisticsServiceImpl;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductStatisticsServiceImplTest {

    @Mock
    ProductRepository productRepository;

    @InjectMocks
    ProductStatisticsServiceImpl service;

    @Test
    void getProductCountForShop_shouldCountOnlyActiveProductsInActiveShop() {
        when(
            productRepository.countProductsByShopIds(
                List.of(2L),
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
        ).thenReturn(List.of(entityCount(2L, 7L)));

        assertThat(service.getProductCountForShop(2L)).isEqualTo(7L);
    }

    @Test
    void getProductCountForShop_shouldReturnZero_whenShopHasNoProducts() {
        assertThat(service.getProductCountForShop(2L)).isZero();
    }

    @Test
    void getProductCountsForShops_shouldReturnCountsByShopId() {
        when(productRepository.countProductsByShopIds(List.of(2L, 3L), ProductStatus.ACTIVE, ShopStatus.ACTIVE))
            .thenReturn(List.of(entityCount(2L, 7L)));

        assertThat(service.getProductCountsForShops(List.of(2L, 3L))).containsExactlyEntriesOf(Map.of(2L, 7L));
    }

    @Test
    void getProductCountsForShops_shouldAvoidQueries_whenIdsAreEmpty() {
        assertThat(service.getProductCountsForShops(List.of())).isEmpty();
        verifyNoInteractions(productRepository);
    }
}
