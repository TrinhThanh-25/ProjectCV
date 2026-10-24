package com.example.demo.payment.validator;

import static com.example.demo.testdata.order.OrderTestData.order;
import static com.example.demo.testdata.order.OrderTestData.unsavedOrder;
import static com.example.demo.testdata.payment.PaymentTestData.codPaymentRequest;
import static com.example.demo.testdata.payment.PaymentTestData.failedPayment;
import static com.example.demo.testdata.payment.PaymentTestData.payment;
import static com.example.demo.testdata.payment.PaymentTestData.pendingPayment;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.demo.common.exception.BusinessValidationException;
import com.example.demo.order.entity.Order;
import com.example.demo.order.exception.InvalidOrderStateException;
import com.example.demo.order.exception.InvalidOrderTotalException;
import com.example.demo.payment.dto.request.PaymentRequest;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentStatus;
import com.example.demo.payment.exception.InvalidPaymentAmountException;
import com.example.demo.payment.exception.InvalidPaymentStateException;
import java.math.BigDecimal;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PaymentValidatorTest {

    private final PaymentValidator validator = new PaymentValidator();

    @ParameterizedTest(name = "{0}")
    @MethodSource("requestsWithoutPaymentMethod")
    void validatePaymentRequest_shouldRejectMissingRequestOrMethod(
        String scenario,
        PaymentRequest request
    ) {
        assertThrows(BusinessValidationException.class, () ->
            validator.validatePaymentRequest(request)
        );
    }

    @Test
    void validatePaymentRequest_shouldAcceptPaymentMethod() {
        assertDoesNotThrow(() -> validator.validatePaymentRequest(codPaymentRequest()));
    }

    @Test
    void validatePendingPayment_shouldAcceptPendingPayment() {
        Payment payment = pendingPayment();

        assertDoesNotThrow(() -> validator.validatePendingPayment(payment));
    }

    @ParameterizedTest(name = "payment status={0} → pending payment required")
    @EnumSource(value = PaymentStatus.class, names = "PENDING", mode = EnumSource.Mode.EXCLUDE)
    void validatePendingPayment_shouldRejectNonPendingPayment(PaymentStatus status) {
        Payment payment = payment(status);

        assertThrows(InvalidPaymentStateException.class, () ->
            validator.validatePendingPayment(payment)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unsavedOrders")
    void validateOrderForPayment_shouldRejectMissingOrUnsavedOrder(String scenario, Order order) {
        assertThrows(InvalidOrderStateException.class, () ->
            validator.validateOrderForPayment(order)
        );
    }

    @ParameterizedTest(name = "order payable total={0} → rejected")
    @NullSource
    @ValueSource(strings = "-1")
    void validateOrderForPayment_shouldRejectMissingOrNegativeTotal(BigDecimal total) {
        Order order = order();
        order.setPayableTotal(total);

        assertThrows(InvalidOrderTotalException.class, () ->
            validator.validateOrderForPayment(order)
        );
    }

    @Test
    void validateOrderForPayment_shouldAcceptZeroTotal() {
        Order order = order();
        order.setPayableTotal(BigDecimal.ZERO);

        assertDoesNotThrow(() -> validator.validateOrderForPayment(order));
    }

    @Test
    void validateRetryAllowed_shouldAcceptFailedPayment() {
        Payment payment = failedPayment();

        assertDoesNotThrow(() -> validator.validateRetryAllowed(payment));
    }

    @ParameterizedTest(name = "previous status={0} → retry rejected")
    @EnumSource(value = PaymentStatus.class, names = "FAILED", mode = EnumSource.Mode.EXCLUDE)
    void validateRetryAllowed_shouldRejectPayment_whenPreviousAttemptDidNotFail(
        PaymentStatus status
    ) {
        Payment payment = payment(status);

        assertThrows(InvalidPaymentStateException.class, () ->
            validator.validateRetryAllowed(payment)
        );
    }

    @ParameterizedTest(name = "payment amount={0} → rejected")
    @NullSource
    @ValueSource(strings = "-1")
    void validateAmount_shouldRejectMissingOrNegativeAmount(BigDecimal amount) {
        assertThrows(InvalidPaymentAmountException.class, () -> validator.validateAmount(amount));
    }

    @ParameterizedTest(name = "payment amount={0} → accepted")
    @ValueSource(strings = { "0", "1.01" })
    void validateAmount_shouldAcceptNonNegativeAmount(BigDecimal amount) {
        assertDoesNotThrow(() -> validator.validateAmount(amount));
    }

    static Stream<Arguments> requestsWithoutPaymentMethod() {
        return Stream.of(
            Arguments.of("missing request", null),
            Arguments.of("missing payment method", new PaymentRequest(null))
        );
    }

    static Stream<Arguments> unsavedOrders() {
        return Stream.of(
            Arguments.of("missing order", null),
            Arguments.of("order without ID", unsavedOrder())
        );
    }
}
