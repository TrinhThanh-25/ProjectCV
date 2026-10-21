package com.example.demo.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.repository.ProductRepository;
import com.example.demo.shop.enums.ShopStatus;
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
            productRepository.countByShopIdAndProductStatusAndShopShopStatus(
                2L,
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
        ).thenReturn(7L);

        assertThat(service.getProductCountForShop(2L)).isEqualTo(7L);
    }
}
