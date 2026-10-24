package com.example.demo.promotion.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.config.RepositoryIntegrationSupport;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.order.enums.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class PlatformVoucherRedemptionRepositoryIT extends RepositoryIntegrationSupport {

    private OrderFixtures orders;

    private VoucherFixtures vouchers;

    @Autowired
    PlatformVoucherRedemptionRepository repository;

    @BeforeEach
    void setUpFixtures() {
        orders = new OrderFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void findByCheckoutId_shouldReturnParentRedemption() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long voucher = vouchers.platformVoucher(10);
        Long id = vouchers.platformRedemption(purchase.checkoutId(), voucher);

        assertThat(
            repository.findByCheckoutId(purchase.checkoutId()).orElseThrow().getId()
        ).isEqualTo(id);
    }

    @Test
    void findByCheckoutId_shouldReturnEmpty_whenParentHasNoRedemption() {
        assertThat(repository.findByCheckoutId(-1L).isEmpty()).isTrue();
    }

    @Test
    void countByPlatformVoucherId_shouldCountRedemptions() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long voucher = vouchers.platformVoucher(10);
        Long id = vouchers.platformRedemption(purchase.checkoutId(), voucher);

        assertThat(repository.countByPlatformVoucherId(voucher)).isEqualTo(1);
    }

    @Test
    void countByPlatformVoucherId_shouldReturnZero_whenVoucherHasNoRedemptions() {
        assertThat(repository.countByPlatformVoucherId(-1L)).isEqualTo(0);
    }

    @Test
    void createRedemption_shouldRejectDuplicate_whenCheckoutAlreadyHasRedemption() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long voucher = vouchers.platformVoucher(10);
        vouchers.platformRedemption(purchase.checkoutId(), voucher);

        assertThrows(DataIntegrityViolationException.class, () ->
            jdbc.update(
                "INSERT INTO platform_voucher_redemptions(checkout_id,platform_voucher_id,applied_discount,redeemed_at) VALUES (?,?,10,CURRENT_TIMESTAMP)",
                purchase.checkoutId(),
                voucher
            )
        );
    }
}
