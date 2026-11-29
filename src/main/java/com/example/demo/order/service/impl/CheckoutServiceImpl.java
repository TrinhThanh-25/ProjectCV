package com.example.demo.order.service.impl;

import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.entity.Cart;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.repository.CheckoutRepository;
import com.example.demo.order.service.CheckoutService;
import com.example.demo.order.service.OrderService;
import com.example.demo.order.validator.CheckoutValidator;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
import com.example.demo.promotion.service.PlatformVoucherRedemptionService;
import com.example.demo.shop.entity.Shop;
import com.example.demo.user.entity.Address;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CheckoutServiceImpl implements CheckoutService {

    // TODO: Replace the demo fee when a shipping fee policy is implemented.
    private static final BigDecimal DEFAULT_SHIPPING_FEE = BigDecimal.valueOf(10000);

    private final CheckoutValidator checkoutValidator;
    private final CheckoutRepository checkoutRepository;
    private final OrderService orderService;
    private final PlatformVoucherRedemptionService platformVoucherRedemptionService;

    @Override
    @Transactional
    public Checkout createCheckout(
        Cart cart,
        CheckoutRequest checkoutRequest,
        Address deliveryAddress
    ) {
        Checkout checkout = Checkout.builder()
            .placedAt(Instant.now())
            .user(cart.getUser())
            .build();
        checkout.setOrders(createListOrders(checkout, cart, deliveryAddress));

        // Calculate without consuming. The creator requires all orders and their parent to be saved.
        BigDecimal platformDiscount = platformVoucherRedemptionService.calculateAppliedDiscount(
            checkout,
            cart.getPlatformVoucher()
        );
        checkout.setPayableTotal(calculatePayableTotal(checkout).subtract(platformDiscount));
        Checkout savedCheckout = checkoutRepository.saveAndFlush(checkout);
        PaymentRequest paymentRequest = new PaymentRequest(checkoutRequest.getPaymentMethod());
        savedCheckout.setOrders(saveOrders(savedCheckout.getOrders(), cart, paymentRequest));
        PlatformVoucherRedemption redemption =
            platformVoucherRedemptionService.createPlatformVoucherRedemption(
                savedCheckout,
                cart.getPlatformVoucher()
            );
        savedCheckout.setPlatformVoucherRedemption(redemption);
        // Use the authoritative persisted snapshot, which may differ from the earlier cart quote.
        BigDecimal appliedDiscount =
            redemption == null ? BigDecimal.ZERO : redemption.getAppliedDiscount();
        applyPlatformDiscountToOrders(savedCheckout.getOrders(), appliedDiscount);
        savedCheckout.setPayableTotal(calculatePayableTotal(savedCheckout));
        return checkoutRepository.saveAndFlush(savedCheckout);
    }

    private List<Order> saveOrders(List<Order> orders, Cart cart, PaymentRequest paymentRequest) {
        return orders
            .stream()
            .map(order -> orderService.saveOrder(order, cart, paymentRequest))
            .collect(Collectors.toCollection(ArrayList::new));
    }

    private void applyPlatformDiscountToOrders(List<Order> orders, BigDecimal discount) {
        List<BigDecimal> bases = orders
            .stream()
            .map(order -> order.getMerchandiseTotal().subtract(order.getDiscountTotal()))
            .toList();
        BigDecimal eligibleTotal = bases.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        checkoutValidator.validatePlatformAllocation(bases, eligibleTotal, discount);
        if (discount.signum() == 0) {
            return;
        }
        List<BigDecimal> allocations = new ArrayList<>();
        BigDecimal remaining = discount;
        for (BigDecimal base : bases) {
            BigDecimal allocation = discount
                .multiply(base)
                .divide(eligibleTotal, 2, RoundingMode.DOWN);
            allocations.add(allocation);
            remaining = remaining.subtract(allocation);
        }
        // Distribute rounding remainder within each order's merchandise cap; never discount shipping.
        for (int index = 0; index < orders.size() && remaining.signum() > 0; index++) {
            BigDecimal extra = remaining.min(bases.get(index).subtract(allocations.get(index)));
            allocations.set(index, allocations.get(index).add(extra));
            remaining = remaining.subtract(extra);
        }
        for (int index = 0; index < orders.size(); index++) {
            if (allocations.get(index).signum() > 0) {
                orderService.applyPlatformDiscount(orders.get(index), allocations.get(index));
            }
        }
    }

    private BigDecimal calculatePayableTotal(Checkout checkout) {
        checkoutValidator.validateOrders(checkout);

        // Order totals already include shop discounts and shipping fees.
        BigDecimal orderTotal = BigDecimal.ZERO;
        for (Order order : checkout.getOrders()) {
            checkoutValidator.validateOrderPayableTotal(order);
            orderTotal = orderTotal.add(order.getPayableTotal());
        }

        return orderTotal;
    }

    private List<Order> createListOrders(Checkout checkout, Cart cart, Address deliveryAddress) {
        List<Shop> shops = cart
            .getCartItems()
            .stream()
            .filter(cartItem -> Boolean.TRUE.equals(cartItem.getIsSelected()))
            .map(cartItem -> cartItem.getProductVariant().getProduct().getShop())
            .distinct()
            .toList();

        return shops
            .stream()
            .map(shop ->
                orderService.createOrder(
                    checkout,
                    cart,
                    shop,
                    deliveryAddress,
                    DEFAULT_SHIPPING_FEE
                )
            )
            .collect(Collectors.toCollection(ArrayList::new));
    }
}
