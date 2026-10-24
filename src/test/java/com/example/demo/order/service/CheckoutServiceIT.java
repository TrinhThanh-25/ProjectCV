package com.example.demo.order.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.order.CheckoutFixtures;
import com.example.demo.fixture.promotion.VoucherFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.promotion.exception.VoucherQuotaExceededException;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

class CheckoutServiceIT extends ServiceIntegrationSupport {

    private CheckoutFixtures checkouts;

    private UserFixtures users;

    private ProductFixtures products;

    private VoucherFixtures vouchers;

    @Autowired
    CheckoutService service;

    @BeforeEach
    void setUpFixtures() {
        checkouts = new CheckoutFixtures(entityManager, transactionManager);
        users = new UserFixtures(entityManager, transactionManager);
        products = new ProductFixtures(entityManager, transactionManager);
        vouchers = new VoucherFixtures(entityManager, transactionManager);
    }

    @Test
    void createCheckout_shouldPersistOrdersItemsPaymentsAndVoucherSnapshots() {
        Long buyer = users.user();
        ProductFixtures.Catalog selected = products.catalog();
        ProductFixtures.Catalog unselected = products.catalog();
        Long cartId = checkouts.cart(buyer);
        checkouts.item(cartId, selected.variantId(), 2, true);
        checkouts.item(cartId, unselected.variantId(), 1, false);
        Long platform = vouchers.platformVoucher(10);
        Long shop = vouchers.shopVoucher(selected.shopId(), 10);
        vouchers.allocation(buyer, platform, 1);
        checkouts.platformVoucher(cartId, platform);
        checkouts.shopVoucher(cartId, shop);
        Long addressId = users.address(buyer, true);
        CheckoutRequest request = new CheckoutRequest();
        request.setAddressId(addressId);
        request.setPaymentMethod(PaymentMethod.COD);
        CheckoutFixtures.Input input = checkouts.input(cartId, addressId);
        Checkout result = service.createCheckout(input.cart(), request, input.address());
        Long checkoutId = result.getId();
        inTransaction(() -> {
            Checkout checkout = entityManager.find(Checkout.class, checkoutId);
            assertThat(checkout.getOrders()).hasSize(1);
            Order order = checkout.getOrders().getFirst();
            assertThat(order.getShop().getId()).isEqualTo(selected.shopId());
            assertThat(order.getCheckout().getId()).isEqualTo(checkoutId);
            assertThat(order.getOrderItems()).hasSize(1);
            assertThat(order.getMerchandiseTotal()).isEqualByComparingTo("200");
            assertThat(order.getShopVoucherRedemption().getAppliedDiscount()).isEqualByComparingTo(
                "20"
            );
            assertThat(
                checkout.getPlatformVoucherRedemption().getAppliedDiscount()
            ).isEqualByComparingTo("18");
            assertThat(checkout.getPayableTotal()).isEqualByComparingTo("10162");
            assertThat(order.getPayments().getFirst().getAmount()).isEqualByComparingTo(
                checkout.getPayableTotal()
            );
            return null;
        });

        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE user_id=? AND platform_voucher_id=?",
                Integer.class,
                buyer,
                platform
            )
        ).isEqualTo(0);
    }

    @Test
    void createCheckout_shouldAllocatePlatformDiscountWithoutRoundingLoss() {
        Long buyer = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        jdbc.update(
            "UPDATE product_variants SET selling_price=1 WHERE id IN (?,?)",
            first.variantId(),
            second.variantId()
        );
        Long cartId = checkouts.cart(buyer);
        checkouts.item(cartId, first.variantId(), 1, true);
        checkouts.item(cartId, second.variantId(), 1, true);
        Long voucher = vouchers.platformVoucher(10);
        jdbc.update(
            "UPDATE platform_vouchers SET discount_type='FIXED_AMOUNT',discount_value=1.01 WHERE id=?",
            voucher
        );
        checkouts.platformVoucher(cartId, voucher);
        vouchers.allocation(buyer, voucher, 1);
        CheckoutRequest request = new CheckoutRequest();
        request.setPaymentMethod(PaymentMethod.COD);
        Long address = users.address(buyer, true);
        CheckoutFixtures.Input input = checkouts.input(cartId, address);
        Checkout checkout = service.createCheckout(input.cart(), request, input.address());
        inTransaction(() -> {
            Checkout loaded = entityManager.find(Checkout.class, checkout.getId());
            assertThat(loaded.getOrders()).hasSize(2);
            BigDecimal payments = jdbc.queryForObject(
                "SELECT SUM(p.amount) FROM payments p JOIN orders o ON p.order_id=o.id WHERE o.checkout_id=?",
                BigDecimal.class,
                checkout.getId()
            );
            assertThat(payments).isEqualByComparingTo("20000.99");
            assertThat(loaded.getPayableTotal()).isEqualByComparingTo(payments);
            assertThat(loaded.getOrders()).allMatch(
                order -> order.getPayableTotal().compareTo(order.getShippingFee()) >= 0
            );
            return null;
        });
    }

    @ParameterizedTest(name = "merchandise={0}/{1} → only shipping remains payable")
    @CsvSource({ "0, 1", "0.30, 0.70" })
    void createCheckout_shouldPersistShippingOnlyPayments_whenPlatformDiscountCoversAllMerchandise(
        BigDecimal firstPrice,
        BigDecimal secondPrice
    ) {
        Long buyer = users.user();
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        jdbc.update(
            "UPDATE product_variants SET selling_price=? WHERE id=?",
            firstPrice,
            first.variantId()
        );
        jdbc.update(
            "UPDATE product_variants SET selling_price=? WHERE id=?",
            secondPrice,
            second.variantId()
        );
        Long cartId = checkouts.cart(buyer);
        checkouts.item(cartId, first.variantId(), 1, true);
        checkouts.item(cartId, second.variantId(), 1, true);
        Long voucherId = vouchers.platformVoucher(10);
        jdbc.update(
            "UPDATE platform_vouchers SET discount_type='FIXED_AMOUNT',discount_value=1 WHERE id=?",
            voucherId
        );
        vouchers.allocation(buyer, voucherId, 1);
        checkouts.platformVoucher(cartId, voucherId);
        Long addressId = users.address(buyer, true);
        CheckoutRequest request = new CheckoutRequest();
        request.setAddressId(addressId);
        request.setPaymentMethod(PaymentMethod.COD);
        CheckoutFixtures.Input input = checkouts.input(cartId, addressId);

        Checkout result = service.createCheckout(input.cart(), request, input.address());

        assertThat(
            jdbc.queryForObject(
                "SELECT payable_total FROM checkouts WHERE id=?",
                BigDecimal.class,
                result.getId()
            )
        ).isEqualByComparingTo("20000");
        assertThat(
            jdbc.queryForList(
                "SELECT p.amount FROM payments p JOIN orders o ON p.order_id=o.id WHERE o.checkout_id=?",
                BigDecimal.class,
                result.getId()
            )
        )
            .hasSize(2)
            .allSatisfy(amount -> assertThat(amount).isEqualByComparingTo("10000"));
        assertThat(
            jdbc.queryForObject(
                "SELECT applied_discount FROM platform_voucher_redemptions WHERE checkout_id=?",
                BigDecimal.class,
                result.getId()
            )
        ).isEqualByComparingTo("1");
    }

    @Test
    void createCheckout_shouldRollBackOrdersItemsAndPayments_whenPlatformQuotaIsExhausted() {
        Long buyer = users.user();
        ProductFixtures.Catalog catalog = products.catalog();
        Long cartId = checkouts.cart(buyer);
        checkouts.item(cartId, catalog.variantId(), 1, true);
        Long voucher = vouchers.platformVoucher(0);
        vouchers.allocation(buyer, voucher, 1);
        checkouts.platformVoucher(cartId, voucher);
        Long addressId = users.address(buyer, true);
        CheckoutFixtures.Input input = checkouts.input(cartId, addressId);
        CheckoutRequest request = new CheckoutRequest();
        request.setPaymentMethod(PaymentMethod.COD);

        assertThrows(VoucherQuotaExceededException.class, () ->
            service.createCheckout(input.cart(), request, input.address())
        );
        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM checkouts WHERE user_id=?", Long.class, buyer)
        ).isEqualTo(0L);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_items", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payments", Long.class)).isZero();
        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM platform_voucher_redemptions", Long.class)
        ).isZero();
        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM shop_voucher_redemptions", Long.class)
        ).isZero();
        assertThat(
            jdbc.queryForObject(
                "SELECT quantity FROM user_platform_vouchers WHERE user_id=? AND platform_voucher_id=?",
                Integer.class,
                buyer,
                voucher
            )
        ).isEqualTo(1);
    }
}
