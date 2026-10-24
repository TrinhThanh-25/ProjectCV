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

class ShopVoucherRedemptionRepositoryIT extends RepositoryIntegrationSupport {

    private OrderFixtures orders;

    private VoucherFixtures vouchers;

    @Autowired
    ShopVoucherRedemptionRepository repository;

    @BeforeEach
    void setUpFixtures() {
        orders = new OrderFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void findByOrderId_shouldReturnParentRedemption() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long voucher = vouchers.shopVoucher(purchase.catalog().shopId(), 10);
        Long id = vouchers.shopRedemption(purchase.orderId(), voucher);

        assertThat(repository.findByOrderId(purchase.orderId()).orElseThrow().getId()).isEqualTo(
            id
        );
    }

    @Test
    void findByOrderId_shouldReturnEmpty_whenParentHasNoRedemption() {
        assertThat(repository.findByOrderId(-1L).isEmpty()).isTrue();
    }

    @Test
    void countByShopVoucherId_shouldCountRedemptions() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long voucher = vouchers.shopVoucher(purchase.catalog().shopId(), 10);
        Long id = vouchers.shopRedemption(purchase.orderId(), voucher);

        assertThat(repository.countByShopVoucherId(voucher)).isEqualTo(1);
    }

    @Test
    void countByShopVoucherId_shouldReturnZero_whenVoucherHasNoRedemptions() {
        assertThat(repository.countByShopVoucherId(-1L)).isEqualTo(0);
    }

    @Test
    void createRedemption_shouldRejectDuplicate_whenOrderAlreadyHasRedemption() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long voucher = vouchers.shopVoucher(purchase.catalog().shopId(), 10);
        vouchers.shopRedemption(purchase.orderId(), voucher);

        assertThrows(DataIntegrityViolationException.class, () ->
            jdbc.update(
                "INSERT INTO shop_voucher_redemptions(order_id,shop_voucher_id,applied_discount,redeemed_at) VALUES (?,?,10,CURRENT_TIMESTAMP)",
                purchase.orderId(),
                voucher
            )
        );
    }
}
