package com.example.demo.promotion.repository;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import java.time.Instant;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class UserPlatformVoucherRepositoryIT extends RepositoryIntegrationSupport {

    private UserFixtures users;

    private VoucherFixtures vouchers;

    @Autowired
    UserPlatformVoucherRepository repository;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void findRetrievableByUserId_shouldFetchOnlyOwnedPositiveAllocations() {
        Long user = users.user();
        Long available = vouchers.platformVoucher(10);
        Long empty = vouchers.platformVoucher(10);
        vouchers.allocation(user, available, 2);
        vouchers.allocation(user, empty, 0);
        vouchers.allocation(users.user(), available, 3);
        List<UserPlatformVoucher> allocations = repository.findRetrievableByUserId(
            user, Instant.now(), pageable()
        ).getContent();

        assertThat(allocations.size()).isEqualTo(1);
        assertThat(allocations.getFirst().getPlatformVoucher().getId()).isEqualTo(available);
        assertThat(Hibernate.isInitialized(allocations.getFirst().getPlatformVoucher())).isTrue();
    }

    @Test
    void findByUserIdAndPlatformVoucherIdAndQuantityGreaterThan_shouldFetchVoucher() {
        Long user = users.user();
        Long available = vouchers.platformVoucher(10);
        Long empty = vouchers.platformVoucher(10);
        vouchers.allocation(user, available, 2);
        vouchers.allocation(user, empty, 0);
        vouchers.allocation(users.user(), available, 3);
        flushAndClear();
        UserPlatformVoucher allocation = repository
            .findByUserIdAndPlatformVoucherIdAndQuantityGreaterThan(user, available, 0)
            .orElseThrow();

        assertThat(Hibernate.isInitialized(allocation.getPlatformVoucher())).isTrue();
    }

    @Test
    void findByUserIdAndPlatformVoucherIdAndQuantityGreaterThan_shouldExcludeZeroQuantityAllocation() {
        Long user = users.user();
        Long available = vouchers.platformVoucher(10);
        Long empty = vouchers.platformVoucher(10);
        vouchers.allocation(user, available, 2);
        vouchers.allocation(user, empty, 0);
        vouchers.allocation(users.user(), available, 3);

        assertThat(
            repository
                .findByUserIdAndPlatformVoucherIdAndQuantityGreaterThan(user, empty, 0)
                .isEmpty()
        ).isTrue();
    }

    @Test
    void findByUserIdAndPlatformVoucherIdAndQuantityGreaterThan_shouldExcludeForeignAllocation() {
        Long owner = users.user();
        Long other = users.user();
        Long voucher = vouchers.platformVoucher(10);
        vouchers.allocation(owner, voucher, 2);

        assertThat(
            repository.findByUserIdAndPlatformVoucherIdAndQuantityGreaterThan(other, voucher, 0)
        ).isEmpty();
    }

    @Test
    void findByUserIdAndPlatformVoucherId_shouldReturnZeroQuantityAllocation() {
        Long user = users.user();
        Long available = vouchers.platformVoucher(10);
        Long empty = vouchers.platformVoucher(10);
        vouchers.allocation(user, available, 2);
        vouchers.allocation(user, empty, 0);
        vouchers.allocation(users.user(), available, 3);

        assertThat(
            repository.findByUserIdAndPlatformVoucherId(user, empty).orElseThrow().getQuantity()
        ).isEqualTo(0);
    }
}
