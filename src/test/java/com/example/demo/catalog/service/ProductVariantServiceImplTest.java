package com.example.demo.catalog.service;

import static com.example.demo.testdata.catalog.ProductTestData.variant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.catalog.converter.ProductVariantConverter;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.catalog.enums.ProductStatus;
import com.example.demo.catalog.exception.InsufficientStockException;
import com.example.demo.catalog.exception.InvalidQuantityException;
import com.example.demo.catalog.repository.ProductVariantRepository;
import com.example.demo.catalog.service.impl.ProductVariantServiceImpl;
import com.example.demo.catalog.validator.InventoryValidator;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.shop.enums.ShopStatus;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProductVariantServiceImplTest {

    @Mock
    EntityManager entityManager;

    @Mock
    ProductVariantRepository productVariantRepository;

    @Mock
    ProductVariantConverter productVariantConverter;

    private ProductVariantServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProductVariantServiceImpl(
            productVariantRepository,
            productVariantConverter,
            new InventoryValidator()
        );
        ReflectionTestUtils.setField(service, "entityManager", entityManager);
    }

    @Test
    void getProductVariantEntity_shouldThrowNotFound_whenEntityIsMissing() {
        assertThrows(ResourceNotFoundException.class, () -> service.getProductVariantEntity(4L));
    }

    @Test
    void getProductVariantEntity_shouldReturnExistingEntity() {
        ProductVariant variant = givenActiveVariant();

        assertThat(service.getProductVariantEntity(4L)).isSameAs(variant);
    }

    @Test
    void validateQuantity_shouldRejectMissingQuantity() {
        assertThrows(InvalidQuantityException.class, () ->
            service.validateQuantity(variant(), (Integer) null)
        );
    }

    @Test
    void validateQuantity_shouldAcceptAvailableQuantity() {
        assertDoesNotThrow(() -> service.validateQuantity(variant(), 8));
    }

    @Test
    void getAvailableStock_shouldSubtractReservations() {
        assertThat(service.getAvailableStock(variant())).isEqualTo(8);
    }

    @ParameterizedTest(name = "reserve={0}, available=8 → reserved={1}")
    @CsvSource({ "1, 3", "3, 5", "8, 10" })
    void reserveStock_shouldIncreaseReservationWithoutChangingOnHand(int quantity, int reserved) {
        ProductVariant variant = givenLockedInventory();
        service.reserveStock(4L, quantity);

        assertThat(variant.getInventory().getReservedQuantity()).isEqualTo(reserved);
        assertThat(variant.getInventory().getOnHandQuantity()).isEqualTo(10);
    }

    @Test
    void reserveStock_shouldPreserveInventory_whenQuantityExceedsAvailableStock() {
        ProductVariant variant = givenLockedInventory();

        assertThrows(InsufficientStockException.class, () -> service.reserveStock(4L, 9));
        assertThat(variant.getInventory().getReservedQuantity()).isEqualTo(2);
    }

    @ParameterizedTest(name = "reserved={0}, consume={1} → onHand={2}, reserved={3}")
    @CsvSource({ "10, 10, 0, 0", "2, 1, 9, 1", "2, 2, 8, 0" })
    void reduceStock_shouldDecreaseOnHandAndReservedQuantities(
        int reserved,
        int quantity,
        int expectedOnHand,
        int expectedReserved
    ) {
        ProductVariant variant = givenReservedInventory();
        variant.getInventory().setReservedQuantity(reserved);
        service.reduceStock(4L, quantity);

        assertThat(variant.getInventory().getReservedQuantity()).isEqualTo(expectedReserved);
        assertThat(variant.getInventory().getOnHandQuantity()).isEqualTo(expectedOnHand);
    }

    @Test
    void reduceStock_shouldPreserveInventory_whenReductionIsInvalid() {
        ProductVariant variant = givenReservedInventory();

        assertThrows(InsufficientStockException.class, () -> service.reduceStock(4L, 3));
        assertThat(variant.getInventory().getOnHandQuantity()).isEqualTo(10);
        assertThat(variant.getInventory().getReservedQuantity()).isEqualTo(2);
    }

    @Test
    void getProductVariantEntities_shouldReturnVariantEntities() {
        List<ProductVariant> variants = List.of(variant());
        when(productVariantRepository.findByProductIdIn(List.of(3L))).thenReturn(variants);

        assertThat(service.getProductVariantEntities(3L)).isSameAs(variants);
    }

    @Test
    void getProductVariants_shouldReturnVariantResponses() {
        List<ProductVariant> variants = List.of(variant());
        when(productVariantRepository.findByProductIdIn(List.of(3L))).thenReturn(variants);
        List<ProductVariantResponse> responses = List.of(new ProductVariantResponse());
        when(productVariantConverter.toResponseList(variants)).thenReturn(responses);

        assertThat(service.getProductVariants(3L)).isSameAs(responses);
    }

    private ProductVariant givenReservedInventory() {
        ProductVariant variant = variant();
        when(productVariantRepository.findById(4L)).thenReturn(Optional.of(variant));
        when(productVariantRepository.findInventoryForUpdateByProductVariantId(4L))
            .thenReturn(Optional.of(variant.getInventory()));
        return variant;
    }

    private ProductVariant givenLockedInventory() {
        ProductVariant variant = givenActiveVariant();
        when(productVariantRepository.findInventoryForUpdateByProductVariantId(4L))
            .thenReturn(Optional.of(variant.getInventory()));
        return variant;
    }

    private ProductVariant givenActiveVariant() {
        ProductVariant variant = variant();
        when(
            productVariantRepository.findByIdAndProductProductStatusAndProductShopShopStatus(
                4L,
                ProductStatus.ACTIVE,
                ShopStatus.ACTIVE
            )
        ).thenReturn(Optional.of(variant));
        return variant;
    }

    @Test
    void getProductVariantEntitiesForProducts_shouldReturnBatchVariants() {
        List<ProductVariant> variants = List.of(variant());
        when(productVariantRepository.findByProductIdIn(List.of(3L, 4L))).thenReturn(variants);

        assertThat(service.getProductVariantEntitiesForProducts(List.of(3L, 4L))).isSameAs(variants);
    }

    @Test
    void getProductVariantEntitiesForProducts_shouldAvoidQueries_whenIdsAreEmpty() {
        assertThat(service.getProductVariantEntitiesForProducts(List.of())).isEmpty();
        verifyNoInteractions(productVariantRepository);
    }
}
