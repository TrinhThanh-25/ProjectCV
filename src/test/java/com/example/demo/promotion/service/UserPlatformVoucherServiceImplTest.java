package com.example.demo.promotion.service;

import static com.example.demo.testdata.common.PaginationTestData.page;
import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.promotion.VoucherTestData.availableUserPlatformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.depletedUserPlatformVoucher;
import static com.example.demo.testdata.promotion.VoucherTestData.expiredUserPlatformVoucher;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.promotion.converter.UserPlatformVoucherConverter;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import com.example.demo.promotion.repository.UserPlatformVoucherRepository;
import com.example.demo.promotion.service.impl.UserPlatformVoucherServiceImpl;
import com.example.demo.promotion.validator.UserPlatformVoucherValidator;
import com.example.demo.user.service.UserService;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.Test;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Mock;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class UserPlatformVoucherServiceImplTest {

    @Mock
    EntityManager entityManager;

    @Mock
    UserPlatformVoucherRepository userPlatformVoucherRepository;

    @Mock
    UserPlatformVoucherConverter userPlatformVoucherConverter;

    @Mock
    UserService userService;

    @Mock
    PlatformVoucherService platformVoucherService;

    private UserPlatformVoucherServiceImpl service;

    @BeforeEach
    void setup() {
        service = new UserPlatformVoucherServiceImpl(
            userPlatformVoucherRepository,
            userPlatformVoucherConverter,
            userService,
            platformVoucherService,
            new UserPlatformVoucherValidator()
        );
        ReflectionTestUtils.setField(service, "entityManager", entityManager);
    }

    @Test
    void getPlatformVouchers_shouldIncludeUsageCountsForRetrievedPage() {
        UserPlatformVoucher current = allocation();
        when(userPlatformVoucherRepository.findRetrievableByUserId(eq(1L), any(), eq(pageable()))).thenReturn(
            page(List.of(current))
        );
        when(platformVoucherService.getRedemptionCounts(List.of(7L))).thenReturn(Map.of(7L, 3L));
        List<PlatformVoucherSummaryResponse> responses = List.of(
            new PlatformVoucherSummaryResponse()
        );
        when(
            userPlatformVoucherConverter.toSummaryResponseList(List.of(current), Map.of(7L, 3L))
        ).thenReturn(responses);

        assertThat(service.getPlatformVouchers(1L, pageable()).content()).containsExactlyElementsOf(responses);

        verify(userService).getUserEntity(1L);
    }

    @Test
    void getPlatformVoucher_shouldReturnOwnedVoucherDetails() {
        UserPlatformVoucher allocation = allocation();
        when(
            userPlatformVoucherRepository.findByUserIdAndPlatformVoucherIdAndQuantityGreaterThan(
                1L,
                7L,
                0
            )
        ).thenReturn(Optional.of(allocation));
        PlatformVoucherDetailResponse response = new PlatformVoucherDetailResponse();
        when(userPlatformVoucherConverter.toDetailResponse(allocation, 0L)).thenReturn(response);

        assertThat(service.getPlatformVoucher(1L, 7L)).isSameAs(response);
    }

    @Test
    void getUserPlatformVoucherEntity_shouldRejectMissingAllocation() {
        assertThrows(ResourceNotFoundException.class, () ->
            service.getUserPlatformVoucherEntity(1L, 7L)
        );
    }

    @Test
    void getUserPlatformVoucherEntity_shouldReturnOwnedPositiveAllocation() {
        UserPlatformVoucher allocation = allocation();
        when(
            userPlatformVoucherRepository.findByUserIdAndPlatformVoucherIdAndQuantityGreaterThan(
                1L,
                7L,
                0
            )
        ).thenReturn(Optional.of(allocation));

        assertThat(service.getUserPlatformVoucherEntity(1L, 7L)).isSameAs(allocation);
    }

    @Test
    void getUserPlatformVoucherEntity_shouldRejectExpiredAllocation() {
        UserPlatformVoucher allocation = expiredUserPlatformVoucher();
        when(
            userPlatformVoucherRepository.findByUserIdAndPlatformVoucherIdAndQuantityGreaterThan(
                1L,
                7L,
                0
            )
        ).thenReturn(Optional.of(allocation));

        assertThrows(ResourceNotFoundException.class, () ->
            service.getUserPlatformVoucherEntity(1L, 7L)
        );
    }

    @Test
    void consumeUserPlatformVoucher_shouldConsumeOneUnit() {
        UserPlatformVoucher allocation = allocation();
        when(userPlatformVoucherRepository.findForUpdateByUserIdAndPlatformVoucherId(1L, 7L))
            .thenReturn(Optional.of(allocation));
        service.consumeUserPlatformVoucher(allocation);

        assertThat(allocation.getQuantity()).isEqualTo(1);

        verify(userPlatformVoucherRepository).saveAndFlush(allocation);
    }

    @Test
    void consumeUserPlatformVoucher_shouldRejectExhaustedAllocationWithoutSaving() {
        UserPlatformVoucher allocation = depletedUserPlatformVoucher();
        when(userPlatformVoucherRepository.findForUpdateByUserIdAndPlatformVoucherId(1L, 7L))
            .thenReturn(Optional.of(allocation));

        assertThrows(VoucherQuotaExceededException.class, () ->
            service.consumeUserPlatformVoucher(allocation)
        );

        verify(userPlatformVoucherRepository, never()).saveAndFlush(any());
    }

    @Test
    void getUserPlatformVoucherAllocationEntity_shouldReturnRawAllocation() {
        UserPlatformVoucher allocation = allocation();
        when(userPlatformVoucherRepository.findByUserIdAndPlatformVoucherId(1L, 7L)).thenReturn(
            Optional.of(allocation)
        );

        assertThat(service.getUserPlatformVoucherAllocationEntity(1L, 7L).orElseThrow()).isSameAs(
            allocation
        );
    }

    private UserPlatformVoucher allocation() {
        return availableUserPlatformVoucher();
    }
}
