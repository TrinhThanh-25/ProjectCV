package com.example.demo.order.service;

import static com.example.demo.testdata.cart.CartTestData.checkoutRequest;
import static com.example.demo.testdata.cart.CartTestData.emptyCart;
import static com.example.demo.testdata.cart.CartTestData.cartForMultiShopCheckout;
import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.order.OrderTestData.order;
import static com.example.demo.testdata.user.AddressTestData.address;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.cart.entity.Cart;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.exception.InvalidCheckoutStateException;
import com.example.demo.order.repository.CheckoutRepository;
import com.example.demo.order.service.impl.CheckoutServiceImpl;
import com.example.demo.order.validator.CheckoutValidator;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import com.example.demo.promotion.service.PlatformVoucherRedemptionService;
import com.example.demo.shop.entity.Shop;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceImplTest {

    @Mock
    CheckoutRepository checkoutRepository;

    @Mock
    OrderService orderService;

    @Mock
    PlatformVoucherRedemptionService platformVoucherRedemptionService;

    private CheckoutServiceImpl service;

    @BeforeEach
    void setup() {
        service = new CheckoutServiceImpl(
            new CheckoutValidator(),
            checkoutRepository,
            orderService,
            platformVoucherRedemptionService
        );
    }

    @Test
    void createCheckout_shouldCreateOrdersOnlyForSelectedShopsAndAssociateCheckout() {
        Cart cart = cartForMultiShopCheckout();
        givenCheckoutDependencies(cart, BigDecimal.ZERO);

        Checkout result = service.createCheckout(cart, checkoutRequest(), address());

        assertThat(
            result
                .getOrders()
                .stream()
                .map(o -> o.getShop().getId())
                .toList()
        ).isEqualTo(List.of(2L, 22L));
        assertThat(result.getOrders()).allSatisfy(order ->
            assertThat(order.getCheckout()).isSameAs(result)
        );
        assertThat(result.getPayableTotal()).isEqualByComparingTo("20002");
        assertThat(result.getPlacedAt()).isNotNull();

        verify(orderService, never()).applyPlatformDiscount(any(), any());
    }

    @Test
    void createCheckout_shouldAllocateRoundingRemainderWithoutDiscountingShipping() {
        Cart cart = cartForMultiShopCheckout();
        givenCheckoutDependencies(cart, money("1.01"));

        Checkout result = service.createCheckout(cart, checkoutRequest(), address());
        ArgumentCaptor<BigDecimal> captor = ArgumentCaptor.forClass(BigDecimal.class);

        verify(orderService, times(2)).applyPlatformDiscount(any(), captor.capture());

        assertThat(
            captor.getAllValues().stream().reduce(BigDecimal.ZERO, BigDecimal::add)
        ).isEqualByComparingTo("1.01");
        assertThat(result.getPayableTotal()).isEqualByComparingTo("20000.99");
        assertThat(result.getOrders()).allSatisfy(order ->
            assertThat(order.getPayableTotal()).isGreaterThanOrEqualTo(order.getShippingFee())
        );
    }

    @ParameterizedTest(name = "quoted discount={0}, redeemed discount={1}")
    @CsvSource({ "1.00, 0.50", "0.50, 1.00", "1.00, 0.00" })
    void createCheckout_shouldUseRedeemedDiscount_whenItDiffersFromQuote(
        BigDecimal quotedDiscount,
        BigDecimal redeemedDiscount
    ) {
        Cart cart = cartForMultiShopCheckout();
        givenCheckoutDependencies(cart, quotedDiscount, redeemedDiscount, BigDecimal.ONE, BigDecimal.ONE);

        Checkout result = service.createCheckout(cart, checkoutRequest(), address());

        assertThat(result.getPayableTotal()).isEqualByComparingTo(
            money("20002").subtract(redeemedDiscount)
        );
        assertThat(
            result
                .getOrders()
                .stream()
                .map(Order::getPayableTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
        ).isEqualByComparingTo(result.getPayableTotal());
        assertThat(
            result
                .getOrders()
                .stream()
                .map(order ->
                    order
                        .getMerchandiseTotal()
                        .add(order.getShippingFee())
                        .subtract(order.getPayableTotal())
                )
                .reduce(BigDecimal.ZERO, BigDecimal::add)
        ).isEqualByComparingTo(redeemedDiscount);
    }

    @ParameterizedTest(name = "eligible bases={0}/{1}, discount={2}")
    @CsvSource({ "0, 0, 0", "0, 1, 1", "0.30, 0.70, 1", "1, 1, 2" })
    void createCheckout_shouldPreserveShipping_whenMerchandiseIsFullyDiscounted(
        BigDecimal firstBase,
        BigDecimal secondBase,
        BigDecimal discount
    ) {
        Cart cart = cartForMultiShopCheckout();
        givenCheckoutDependencies(cart, discount, discount, firstBase, secondBase);

        Checkout result = service.createCheckout(cart, checkoutRequest(), address());

        assertThat(result.getPayableTotal()).isEqualByComparingTo("20000");
        assertThat(result.getOrders()).allSatisfy(order ->
            assertThat(order.getPayableTotal()).isEqualByComparingTo(order.getShippingFee())
        );
    }

    @Test
    void createCheckout_shouldRejectCheckout_whenCartIsEmpty() {
        Cart cart = emptyCart();
        when(platformVoucherRedemptionService.calculateAppliedDiscount(any(), isNull())).thenReturn(
            BigDecimal.ZERO
        );

        assertThrows(InvalidCheckoutStateException.class, () ->
            service.createCheckout(cart, checkoutRequest(), address())
        );

        verifyNoInteractions(checkoutRepository, orderService);
    }

    private void givenCheckoutDependencies(Cart cart, BigDecimal discount) {
        givenCheckoutDependencies(cart, discount, discount, BigDecimal.ONE, BigDecimal.ONE);
    }

    private void givenCheckoutDependencies(
        Cart cart,
        BigDecimal quotedDiscount,
        BigDecimal appliedDiscount,
        BigDecimal firstBase,
        BigDecimal secondBase
    ) {
        stubOrderCreation(cart, Map.of(2L, firstBase, 22L, secondBase));
        stubCheckoutPersistence(cart);
        stubPlatformDiscount(cart, quotedDiscount, appliedDiscount);
    }

    private void stubOrderCreation(Cart cart, Map<Long, BigDecimal> bases) {
        when(
            orderService.createOrder(any(), same(cart), any(), any(), eq(money("10000")))
        ).thenAnswer(i -> {
            Order order = order();
            order.setId(((Shop) i.getArgument(2)).getId());
            order.setCheckout(i.getArgument(0));
            order.setShop(i.getArgument(2));
            BigDecimal base = bases.get(order.getShop().getId());
            order.setMerchandiseTotal(base);
            order.setDiscountTotal(BigDecimal.ZERO);
            order.setShippingFee(money("10000"));
            order.setPayableTotal(money("10000").add(base));
            return order;
        });
    }

    private void stubCheckoutPersistence(Cart cart) {
        when(checkoutRepository.saveAndFlush(any())).thenAnswer(i -> {
            Checkout checkout = i.getArgument(0);
            checkout.setId(5L);
            return checkout;
        });
        when(orderService.saveOrder(any(), same(cart), any())).thenAnswer(i -> i.getArgument(0));
    }

    private void stubPlatformDiscount(Cart cart, BigDecimal quotedDiscount, BigDecimal appliedDiscount) {
        when(
            platformVoucherRedemptionService.calculateAppliedDiscount(
                any(),
                same(cart.getPlatformVoucher())
            )
        ).thenReturn(quotedDiscount);
        if (appliedDiscount.signum() > 0) {
            PlatformVoucherRedemption redemption = new PlatformVoucherRedemption();
            redemption.setAppliedDiscount(appliedDiscount);
            when(
                platformVoucherRedemptionService.createPlatformVoucherRedemption(
                    any(),
                    same(cart.getPlatformVoucher())
                )
            ).thenReturn(redemption);
            doAnswer(i -> {
                Order order = i.getArgument(0);
                order.setPayableTotal(
                    order.getPayableTotal().subtract(i.<BigDecimal>getArgument(1))
                );
                return null;
            })
                .when(orderService)
                .applyPlatformDiscount(any(), any());
        }
    }
}
