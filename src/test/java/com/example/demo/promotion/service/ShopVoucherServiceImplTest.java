package com.example.demo.promotion.service;

import static com.example.demo.testdata.common.PaginationTestData.page;
import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.promotion.VoucherTestData.expiredShopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.shopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.unlimitedShopVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.zeroQuotaShopVoucher;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.promotion.converter.ShopVoucherConverter;
import com.example.demo.promotion.dto.response.ShopVoucherDetailResponse;
import com.example.demo.promotion.dto.response.ShopVoucherSummaryResponse;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.repository.ShopVoucherRepository;
import com.example.demo.promotion.repository.VoucherUsageCount;
import com.example.demo.promotion.service.impl.ShopVoucherServiceImpl;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.shop.service.ShopService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Mock;

@ExtendWith(MockitoExtension.class)
class ShopVoucherServiceImplTest {

    @Mock
    ShopVoucherRepository shopVoucherRepository;

    @Mock
    ShopVoucherConverter shopVoucherConverter;

    @Mock
    ShopService shopService;

    @InjectMocks
    ShopVoucherServiceImpl service;

    @Test
    void getShopVoucherEntity_shouldThrowNotFound_whenEntityIsMissing() {
        assertThrows(ResourceNotFoundException.class, () -> service.getShopVoucherEntity(2L, 8L));
    }

    @Test
    void getShopVoucherEntity_shouldReturnExistingEntity() {
        ShopVoucher voucher = shopVoucher();
        when(
            shopVoucherRepository.findByIdAndShopIdAndShopShopStatus(8L, 2L, ShopStatus.ACTIVE)
        ).thenReturn(Optional.of(voucher));

        assertThat(service.getShopVoucherEntity(2L, 8L)).isSameAs(voucher);
    }

    @Test
    void getShopVoucherEntity_shouldRejectExpiredVoucher() {
        ShopVoucher voucher = expiredShopVoucher();
        when(
            shopVoucherRepository.findByIdAndShopIdAndShopShopStatus(8L, 2L, ShopStatus.ACTIVE)
        ).thenReturn(Optional.of(voucher));

        assertThrows(ResourceNotFoundException.class, () -> service.getShopVoucherEntity(2L, 8L));
    }

    @Test
    void getShopVoucherEntity_shouldRejectExhaustedVoucher() {
        ShopVoucher voucher = zeroQuotaShopVoucher();
        when(
            shopVoucherRepository.findByIdAndShopIdAndShopShopStatus(8L, 2L, ShopStatus.ACTIVE)
        ).thenReturn(Optional.of(voucher));

        assertThrows(ResourceNotFoundException.class, () -> service.getShopVoucherEntity(2L, 8L));
    }

    @Test
    void getShopVoucherEntity_shouldAcceptUnlimitedQuota() {
        ShopVoucher voucher = unlimitedShopVoucher();
        when(
            shopVoucherRepository.findByIdAndShopIdAndShopShopStatus(8L, 2L, ShopStatus.ACTIVE)
        ).thenReturn(Optional.of(voucher));

        assertThat(service.getShopVoucherEntity(2L, 8L)).isSameAs(voucher);
    }

    @Test
    void getShopVouchers_shouldIncludeUsageCountsInResponses() {
        ShopVoucher voucher = shopVoucher();
        when(shopVoucherRepository.findRetrievableByShopId(eq(2L), eq(ShopStatus.ACTIVE), any(), eq(pageable()))).thenReturn(
            page(List.of(voucher))
        );
        List<ShopVoucherSummaryResponse> responses = List.of(new ShopVoucherSummaryResponse());
        when(shopVoucherConverter.toSummaryResponseList(List.of(voucher), Map.of())).thenReturn(
            responses
        );

        assertThat(service.getShopVouchers(2L, pageable()).content()).containsExactlyElementsOf(responses);
    }

    @Test
    void getShopVoucher_shouldIncludePersistedUsageCount() {
        ShopVoucher voucher = shopVoucher();
        when(
            shopVoucherRepository.findByIdAndShopIdAndShopShopStatus(8L, 2L, ShopStatus.ACTIVE)
        ).thenReturn(Optional.of(voucher));
        VoucherUsageCount voucherUsageCount = mock(VoucherUsageCount.class);
        when(voucherUsageCount.getVoucherId()).thenReturn(8L);
        when(voucherUsageCount.getUsedCount()).thenReturn(4L);
        when(shopVoucherRepository.countRedemptionsByVoucherIds(List.of(8L))).thenReturn(
            List.of(voucherUsageCount)
        );
        ShopVoucherDetailResponse response = new ShopVoucherDetailResponse();
        when(shopVoucherConverter.toDetailResponse(voucher, 4L)).thenReturn(response);

        assertThat(service.getShopVoucher(2L, 8L)).isSameAs(response);
    }

    @Test
    void getRedemptionCounts_shouldReturnEmptyCounts_whenNoVoucherIdsAreRequested() {
        assertThat(service.getRedemptionCounts(List.of())).isEmpty();

        verifyNoInteractions(shopVoucherRepository);
    }
}
