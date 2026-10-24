package com.example.demo.promotion.service;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.promotion.dto.response.PlatformVoucherDetailResponse;
import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.promotion.exception.VoucherInactiveException;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

class UserPlatformVoucherServiceIT extends ServiceIntegrationSupport {

    private UserFixtures users;

    private OrderFixtures orders;

    private VoucherFixtures vouchers;

    @Autowired
    UserPlatformVoucherService service;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void getPlatformVouchers_shouldReturnOnlyOwnedPositiveUnexpiredAllocations() {
        Long userId = users.user();
        Long otherUserId = users.user();
        Long expiring = vouchers.platformVoucher(null);
        Long nonExpiring = vouchers.platformVoucher(null);
        Long upcoming = vouchers.platformVoucher(null);
        Long expired = vouchers.platformVoucher(null);
        Long consumed = vouchers.platformVoucher(null);
        Long foreign = vouchers.platformVoucher(null);
        vouchers.allocation(userId, expiring, 2);
        vouchers.allocation(userId, nonExpiring, 3);
        vouchers.allocation(userId, upcoming, 1);
        vouchers.allocation(userId, expired, 1);
        vouchers.allocation(userId, consumed, 0);
        vouchers.allocation(otherUserId, foreign, 1);
        jdbc.update(
            "UPDATE platform_vouchers SET valid_until=? WHERE id=?",
            Instant.parse("2998-12-31T17:00:00Z").atOffset(ZoneOffset.UTC),
            expiring
        );
        jdbc.update(
            "UPDATE platform_vouchers SET valid_from=? WHERE id=?",
            Instant.parse("2998-12-31T17:00:00Z").atOffset(ZoneOffset.UTC),
            upcoming
        );
        jdbc.update(
            "UPDATE platform_vouchers SET valid_until=? WHERE id=?",
            Instant.parse("1999-12-31T17:00:00Z").atOffset(ZoneOffset.UTC),
            expired
        );

        List<PlatformVoucherSummaryResponse> responses = service.getPlatformVouchers(userId, pageable()).content();

        assertThat(responses)
            .extracting("id", "quantity", "available")
            .containsExactlyInAnyOrder(
                tuple(expiring, 2, true),
                tuple(nonExpiring, 3, true),
                tuple(upcoming, 1, false)
            );
    }

    @Test
    void getPlatformVouchers_shouldShowUnavailableAllocation_whenGlobalQuotaIsExhausted() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long voucherId = vouchers.platformVoucher(1);
        vouchers.allocation(purchase.userId(), voucherId, 2);
        vouchers.platformRedemption(purchase.checkoutId(), voucherId);

        List<PlatformVoucherSummaryResponse> responses = service.getPlatformVouchers(
            purchase.userId(), pageable()
        ).content();

        assertThat(responses)
            .extracting("id", "quantity", "available")
            .containsExactly(tuple(voucherId, 2, false));
    }

    @Test
    void getPlatformVouchers_shouldReturnEmptyList_whenUserHasNoAllocations() {
        Long userId = users.user();

        assertThat(service.getPlatformVouchers(userId, pageable()).content()).isEmpty();
    }

    @Test
    void getPlatformVouchers_shouldRejectMissingUser() {
        assertThrows(ResourceNotFoundException.class, () -> service.getPlatformVouchers(-1L, pageable()));
    }

    @Test
    void getPlatformVoucher_shouldReturnAvailableUserAllocation() {
        Long user = users.user();
        Long voucher = vouchers.platformVoucher(null);
        vouchers.allocation(user, voucher, 1);
        PlatformVoucherDetailResponse detail = service.getPlatformVoucher(user, voucher);

        assertThat(detail.getId()).isEqualTo(voucher);
        assertThat(detail.getQuantity()).isEqualTo(1);
        assertThat(detail.getAvailable()).isTrue();
    }

    @Test
    void getPlatformVoucher_shouldRejectExpiredAllocation() {
        Long userId = users.user();
        Long voucherId = vouchers.platformVoucher(null);
        vouchers.allocation(userId, voucherId, 1);
        jdbc.update(
            "UPDATE platform_vouchers SET valid_until=? WHERE id=?",
            Instant.parse("1999-12-31T17:00:00Z").atOffset(ZoneOffset.UTC),
            voucherId
        );

        assertThrows(ResourceNotFoundException.class, () ->
            service.getPlatformVoucher(userId, voucherId)
        );
    }

    @Test
    void getPlatformVoucher_shouldRejectForeignAllocation() {
        Long ownerId = users.user();
        Long otherUserId = users.user();
        Long voucherId = vouchers.platformVoucher(null);
        vouchers.allocation(ownerId, voucherId, 1);

        assertThrows(ResourceNotFoundException.class, () ->
            service.getPlatformVoucher(otherUserId, voucherId)
        );
    }

    @Test
    void getPlatformVoucher_shouldRejectMissingAllocation() {
        Long userId = users.user();
        Long voucherId = vouchers.platformVoucher(null);

        assertThrows(ResourceNotFoundException.class, () ->
            service.getPlatformVoucher(userId, voucherId)
        );
    }

    @Test
    void getPlatformVoucher_shouldMarkVoucherUnavailable_whenGlobalQuotaIsExhaustedDespiteUserQuantity() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long voucher = vouchers.platformVoucher(1);
        vouchers.allocation(purchase.userId(), voucher, 2);
        vouchers.platformRedemption(purchase.checkoutId(), voucher);
        PlatformVoucherDetailResponse response = service.getPlatformVoucher(
            purchase.userId(),
            voucher
        );

        assertThat(response.getQuantity()).isEqualTo(2);
        assertThat(response.getAvailable()).isFalse();
    }

    @Test
    void consumeUserPlatformVoucher_shouldPersistZeroAndHideConsumedAllocation() {
        Long user = users.user();
        Long voucher = vouchers.platformVoucher(null);
        vouchers.allocation(user, voucher, 1);
        service.consumeUserPlatformVoucher(service.getUserPlatformVoucherEntity(user, voucher));

        assertThat(service.getPlatformVouchers(user, pageable()).content()).isEmpty();
        assertThrows(ResourceNotFoundException.class, () ->
            service.getUserPlatformVoucherEntity(user, voucher)
        );

        UserPlatformVoucher raw = service
            .getUserPlatformVoucherAllocationEntity(user, voucher)
            .orElseThrow();

        assertThat(raw.getQuantity()).isEqualTo(0);
    }

    @Test
    void consumeUserPlatformVoucher_shouldRejectConsumedAllocation() {
        Long user = users.user();
        Long voucher = vouchers.platformVoucher(null);
        Long allocationId = vouchers.allocation(user, voucher, 1);
        service.consumeUserPlatformVoucher(service.getUserPlatformVoucherEntity(user, voucher));
        UserPlatformVoucher raw = service
            .getUserPlatformVoucherAllocationEntity(user, voucher)
            .orElseThrow();

        assertThrows(VoucherQuotaExceededException.class, () ->
            service.consumeUserPlatformVoucher(raw)
        );
        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE id=?",
                Integer.class,
                allocationId
            )
        ).isZero();
    }

    @Test
    void consumeUserPlatformVoucher_shouldCommitExactlyOneUnitOfReduction_whenMultipleUnitsRemain() {
        Long userId = users.user();
        Long voucherId = vouchers.platformVoucher(null);
        Long allocationId = vouchers.allocation(userId, voucherId, 3);

        service.consumeUserPlatformVoucher(service.getUserPlatformVoucherEntity(userId, voucherId));

        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE id=?",
                Integer.class,
                allocationId
            )
        ).isEqualTo(2);
    }

    @Test
    void consumeUserPlatformVoucher_shouldPreserveQuantity_whenAllocatedVoucherHasExpired() {
        Long userId = users.user();
        Long voucherId = vouchers.platformVoucher(null);
        Long allocationId = vouchers.allocation(userId, voucherId, 1);
        jdbc.update(
            "UPDATE platform_vouchers SET valid_until=? WHERE id=?",
            Instant.parse("1999-12-31T17:00:00Z").atOffset(ZoneOffset.UTC),
            voucherId
        );
        UserPlatformVoucher allocation = service
            .getUserPlatformVoucherAllocationEntity(userId, voucherId)
            .orElseThrow();

        assertThrows(VoucherInactiveException.class, () ->
            service.consumeUserPlatformVoucher(allocation)
        );

        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE id=?",
                Integer.class,
                allocationId
            )
        ).isEqualTo(1);
    }

    @ParameterizedTest(name = "quantity={0}, expiry={1} → raw allocation remains retrievable")
    @CsvSource({ "0, 2998-12-31T17:00:00Z", "1, 1999-12-31T17:00:00Z", "0, 1999-12-31T17:00:00Z" })
    void getUserPlatformVoucherAllocationEntity_shouldReturnAllocationRegardlessOfEligibility(
        int quantity,
        Instant validUntil
    ) {
        Long userId = users.user();
        Long voucherId = vouchers.platformVoucher(null);
        Long allocationId = vouchers.allocation(userId, voucherId, quantity);
        jdbc.update("UPDATE platform_vouchers SET valid_until=? WHERE id=?", validUntil.atOffset(ZoneOffset.UTC), voucherId);

        UserPlatformVoucher allocation = service
            .getUserPlatformVoucherAllocationEntity(userId, voucherId)
            .orElseThrow();

        assertThat(allocation.getId()).isEqualTo(allocationId);
        assertThat(allocation.getQuantity()).isEqualTo(quantity);
        assertThat(allocation.getPlatformVoucher().getId()).isEqualTo(voucherId);
        assertThat(allocation.getPlatformVoucher().getValidUntil()).isEqualTo(validUntil);
    }

    @Test
    void getUserPlatformVoucherAllocationEntity_shouldReturnEmpty_whenAllocationDoesNotExist() {
        Long userId = users.user();
        Long voucherId = vouchers.platformVoucher(null);

        assertThat(service.getUserPlatformVoucherAllocationEntity(userId, voucherId)).isEmpty();
    }

    @Test
    void getUserPlatformVoucherAllocationEntity_shouldReturnEmpty_whenAllocationBelongsToAnotherUser() {
        Long ownerId = users.user();
        Long otherUserId = users.user();
        Long voucherId = vouchers.platformVoucher(null);
        vouchers.allocation(ownerId, voucherId, 1);

        assertThat(
            service.getUserPlatformVoucherAllocationEntity(otherUserId, voucherId)
        ).isEmpty();
    }
}
