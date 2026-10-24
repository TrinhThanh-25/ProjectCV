package com.example.demo.promotion.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.entity.Order;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ShopVoucherRedemptionServiceIT extends ServiceIntegrationSupport {

    private UserFixtures users;

    private ProductFixtures products;

    private OrderFixtures orders;

    private VoucherFixtures vouchers;

    @Autowired
    ShopVoucherRedemptionService service;

    @BeforeEach
    void setUpFixtures() {
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
        orders = new OrderFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void createShopVoucherRedemption_shouldReuseSnapshot_whenRedemptionIsRepeated() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.PENDING);
        Long voucherId = vouchers.shopVoucher(purchase.catalog().shopId(), 10);
        Order order = orders.orderEntity(purchase.orderId());
        ShopVoucher voucher = entityManager.find(ShopVoucher.class, voucherId);
        Long id = service.createShopVoucherRedemption(order, voucher).getId();
        ShopVoucherRedemption repeated = service.createShopVoucherRedemption(
            orders.orderEntity(purchase.orderId()),
            entityManager.find(ShopVoucher.class, voucherId)
        );

        assertThat(repeated.getId()).isEqualTo(id);
        assertThat(new BigDecimal("20").compareTo(repeated.getAppliedDiscount())).isEqualTo(0);
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM shop_voucher_redemptions WHERE order_id=?",
                Long.class,
                purchase.orderId()
            )
        ).isEqualTo(1L);
        assertThat(
            jdbc.queryForObject(
                "SELECT usage_limit FROM shop_vouchers WHERE id=?",
                Integer.class,
                voucherId
            )
        ).isEqualTo(10);
    }

    @Test
    void createShopVoucherRedemption_shouldRejectSecondOrder_whenShopQuotaIsExhausted() {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = users.user();
        Long voucher = vouchers.shopVoucher(catalog.shopId(), 1);
        OrderFixtures.Purchase first = orders.purchase(user, catalog, OrderStatus.PENDING);
        OrderFixtures.Purchase second = orders.purchase(user, catalog, OrderStatus.PENDING);
        vouchers.shopRedemption(first.orderId(), voucher);

        assertThrows(VoucherQuotaExceededException.class, () ->
            service.createShopVoucherRedemption(
                orders.orderEntity(second.orderId()),
                entityManager.find(ShopVoucher.class, voucher)
            )
        );
        assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM shop_voucher_redemptions WHERE order_id=?",
                Long.class,
                second.orderId()
            )
        ).isEqualTo(0L);
    }
}
