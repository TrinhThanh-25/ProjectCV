package com.example.demo.order.validator;

import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.exception.InvalidCheckoutStateException;
import com.example.demo.order.exception.InvalidOrderTotalException;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CheckoutValidator {

    public void validatePlatformAllocation(
        List<BigDecimal> bases,
        BigDecimal eligibleTotal,
        BigDecimal discount
    ) {
        if (
            discount == null ||
            discount.signum() < 0 ||
            bases.stream().anyMatch(base -> base.signum() < 0) ||
            discount.compareTo(eligibleTotal) > 0
        ) {
            throw new InvalidOrderTotalException("Platform discount exceeds eligible merchandise");
        }
    }

    public void validateOrders(Checkout checkout) {
        if (checkout == null || checkout.getOrders() == null || checkout.getOrders().isEmpty()) {
            throw new InvalidCheckoutStateException(
                "Checkout must contain orders before calculating payable total"
            );
        }
    }

    public void validateOrderPayableTotal(Order order) {
        if (
            order == null || order.getPayableTotal() == null || order.getPayableTotal().signum() < 0
        ) {
            throw new InvalidOrderTotalException("Order payable total is invalid");
        }
    }

    public void validateAppliedDiscount(BigDecimal platformDiscount, BigDecimal orderTotal) {
        if (
            platformDiscount == null ||
            platformDiscount.signum() < 0 ||
            platformDiscount.compareTo(orderTotal) > 0
        ) {
            throw new InvalidOrderTotalException("Applied platform discount is invalid");
        }
    }
}
