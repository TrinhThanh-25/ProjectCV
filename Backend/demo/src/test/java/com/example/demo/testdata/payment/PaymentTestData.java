package com.example.demo.testdata.payment;

import static com.example.demo.testdata.common.TimeTestData.EVENT_TIME;
import static com.example.demo.testdata.order.OrderTestData.pendingOrder;

import com.example.demo.order.entity.Order;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.payment.enums.PaymentStatus;

public final class PaymentTestData {

    private PaymentTestData() {}

    public static Payment pendingPayment() {
        Order order = pendingOrder();
        Payment payment = Payment.builder()
            .id(14L)
            .order(order)
            .amount(order.getPayableTotal())
            .paymentMethod(PaymentMethod.MOMO)
            .paymentStatus(PaymentStatus.PENDING)
            .build();
        order.getPayments().add(payment);
        return payment;
    }

    public static Payment successfulPayment() {
        Payment payment = pendingPayment();
        payment.setPaymentStatus(PaymentStatus.SUCCESS);
        payment.setPaidAt(EVENT_TIME.plusHours(1));
        payment.setProviderReference("MOMO-14");
        return payment;
    }

    public static Payment failedPayment() {
        Payment payment = pendingPayment();
        payment.setPaymentStatus(PaymentStatus.FAILED);
        return payment;
    }

    public static Payment codPayment() {
        Payment payment = pendingPayment();
        payment.setPaymentMethod(PaymentMethod.COD);
        return payment;
    }

    public static Payment payment(PaymentStatus status) {
        return switch (status) {
            case PENDING -> pendingPayment();
            case SUCCESS -> successfulPayment();
            case FAILED -> failedPayment();
        };
    }

    public static PaymentRequest momoPaymentRequest() {
        return new PaymentRequest(PaymentMethod.MOMO);
    }

    public static PaymentRequest codPaymentRequest() {
        return new PaymentRequest(PaymentMethod.COD);
    }
}
