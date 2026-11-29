package com.example.demo.promotion.service;

import static com.example.demo.testdata.common.PaginationTestData.page;
import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.promotion.VoucherTestData.platformVoucher;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.promotion.converter.PlatformVoucherConverter;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.repository.PlatformVoucherRepository;
import com.example.demo.promotion.repository.VoucherUsageCount;
import com.example.demo.promotion.service.impl.PlatformVoucherServiceImpl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Mock;

@ExtendWith(MockitoExtension.class)
class PlatformVoucherServiceImplTest {

    @Mock
    PlatformVoucherRepository platformVoucherRepository;

    @Mock
    PlatformVoucherConverter platformVoucherConverter;

    @InjectMocks
    PlatformVoucherServiceImpl service;

    @Test
    void getPlatformVoucherEntity_shouldThrowNotFound_whenEntityIsMissing() {
        assertThrows(ResourceNotFoundException.class, () -> service.getPlatformVoucherEntity(7L));
    }

    @Test
    void getPlatformVoucherEntity_shouldReturnExistingEntity() {
        PlatformVoucher voucher = platformVoucher();
        when(platformVoucherRepository.findById(7L)).thenReturn(Optional.of(voucher));

        assertThat(service.getPlatformVoucherEntity(7L)).isSameAs(voucher);
    }

    @Test
    void getPlatformVouchers_shouldIncludeUsageCountsInResponses() {
        PlatformVoucher voucher = platformVoucher();
        when(
            platformVoucherRepository.findByValidUntilIsNullOrValidUntilGreaterThan(any(), eq(pageable()))
        ).thenReturn(page(List.of(voucher)));
        List<PlatformVoucherSummaryResponse> responses = List.of(
            new PlatformVoucherSummaryResponse()
        );
        when(platformVoucherConverter.toSummaryResponseList(List.of(voucher), Map.of())).thenReturn(
            responses
        );

        assertThat(service.getPlatformVouchers(pageable()).content()).containsExactlyElementsOf(responses);
    }

    @Test
    void getPlatformVoucher_shouldIncludePersistedUsageCount() {
        PlatformVoucher voucher = platformVoucher();
        when(platformVoucherRepository.findById(7L)).thenReturn(Optional.of(voucher));
        VoucherUsageCount voucherUsageCount = mock(VoucherUsageCount.class);
        when(voucherUsageCount.getVoucherId()).thenReturn(7L);
        when(voucherUsageCount.getUsedCount()).thenReturn(4L);
        when(platformVoucherRepository.countRedemptionsByVoucherIds(List.of(7L))).thenReturn(
            List.of(voucherUsageCount)
        );
        PlatformVoucherDetailResponse response = new PlatformVoucherDetailResponse();
        when(platformVoucherConverter.toDetailResponse(voucher, 4L)).thenReturn(response);

        assertThat(service.getPlatformVoucher(7L)).isSameAs(response);
    }

    @Test
    void getRedemptionCounts_shouldReturnEmptyCounts_whenNoVoucherIdsAreRequested() {
        assertThat(service.getRedemptionCounts(List.of())).isEmpty();

        verifyNoInteractions(platformVoucherRepository);
    }
}
