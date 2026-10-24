package com.example.demo.promotion.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.promotion.entity.PlatformVoucher;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PlatformVoucherRedemptionServiceIT extends ServiceIntegrationSupport {

    private UserFixtures users;

    private ProductFixtures products;

    private OrderFixtures orders;

    private VoucherFixtures vouchers;

    @Autowired
    PlatformVoucherRedemptionService service;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void createPlatformVoucherRedemption_shouldBeIdempotentAndConsumeOneAllocation() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long voucherId = vouchers.platformVoucher(10);
        vouchers.allocation(purchase.userId(), voucherId, 2);
        Checkout checkout = orders.checkoutEntity(purchase.checkoutId());
        PlatformVoucher voucher = entityManager.find(PlatformVoucher.class, voucherId);
        PlatformVoucherRedemption redemption = service.createPlatformVoucherRedemption(
            checkout,
            voucher
        );
        Long id = redemption.getId();
        PlatformVoucherRedemption repeated = service.createPlatformVoucherRedemption(
            orders.checkoutEntity(purchase.checkoutId()),
            entityManager.find(PlatformVoucher.class, voucherId)
        );

        assertThat(repeated.getId()).isEqualTo(id);
        assertThat(new BigDecimal("18").compareTo(repeated.getAppliedDiscount())).isEqualTo(0);
        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE user_id=? AND platform_voucher_id=?",
                Integer.class,
                purchase.userId(),
                voucherId
            )
        ).isEqualTo(1);
        assertThat(
            jdbc.queryForObject(
                "SELECT usage_limit FROM platform_vouchers WHERE id=?",
                Integer.class,
                voucherId
            )
        ).isEqualTo(10);
    }

    @Test
    void createPlatformVoucherRedemption_shouldPreserveAllocation_whenQuotaIsExhausted() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        Long voucher = vouchers.platformVoucher(1);
        vouchers.allocation(user, voucher, 2);
        OrderFixtures.Purchase first = orders.purchase(user, catalog, OrderStatus.PENDING);
        OrderFixtures.Purchase second = orders.purchase(user, catalog, OrderStatus.PENDING);
        vouchers.platformRedemption(first.checkoutId(), voucher);

        assertThrows(VoucherQuotaExceededException.class, () ->
            service.createPlatformVoucherRedemption(
                orders.checkoutEntity(second.checkoutId()),
                entityManager.find(PlatformVoucher.class, voucher)
            )
        );
        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE user_id=? AND platform_voucher_id=?",
                Integer.class,
                user,
                voucher
            )
        ).isEqualTo(2);
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM platform_voucher_redemptions WHERE checkout_id=?",
                Long.class,
                second.checkoutId()
            )
        ).isEqualTo(0L);
    }
}
