package com.example.demo.payment.service;

import static com.example.demo.testdata.common.MoneyTestData.money;
import static com.example.demo.testdata.order.OrderTestData.order;
import static com.example.demo.testdata.payment.PaymentTestData.codPaymentRequest;
import static com.example.demo.testdata.payment.PaymentTestData.failedPayment;
import static com.example.demo.testdata.payment.PaymentTestData.pendingPayment;
import static com.example.demo.testdata.payment.PaymentTestData.successfulPayment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.order.entity.Order;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.payment.converter.PaymentConverter;
import com.example.demo.payment.dto.response.PaymentResponse;
import com.example.demo.payment.entity.Payment;
import com.example.demo.payment.enums.PaymentMethod;
import com.example.demo.payment.enums.PaymentStatus;
import com.example.demo.payment.exception.InvalidPaymentAmountException;
import com.example.demo.payment.exception.InvalidPaymentStateException;
import com.example.demo.payment.repository.PaymentRepository;
import com.example.demo.payment.service.impl.PaymentServiceImpl;
import com.example.demo.payment.validator.PaymentValidator;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    PaymentRepository paymentRepository;

    @Mock
    PaymentConverter paymentConverter;

    private PaymentServiceImpl service;

    @BeforeEach
    void setup() {
        service = new PaymentServiceImpl(
            paymentRepository,
            paymentConverter,
            new PaymentValidator()
        );
    }

    @Test
    void createPendingPaymentForOrder_shouldUseOrderPayableAmount() {
        Order order = order();
        when(paymentRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        Payment payment = service.createPendingPaymentForOrder(order, codPaymentRequest());

        assertThat(payment.getOrder()).isSameAs(order);
        assertThat(payment.getAmount()).isEqualTo(order.getPayableTotal());
        assertThat(payment.getPaymentMethod()).isEqualTo(PaymentMethod.COD);
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(payment.getPaidAt()).isNull();
        assertThat(payment.getProviderReference()).isNull();
    }

    @Test
    void createPendingPaymentForOrder_shouldRejectDuplicatePendingPayment() {
        Payment existing = pendingPayment();
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(6L)).thenReturn(
            Optional.of(existing)
        );

        assertThrows(InvalidPaymentStateException.class, () ->
            service.createPendingPaymentForOrder(order(), codPaymentRequest())
        );

        verify(paymentRepository, never()).save(any());
    }

    @Test
    void createPendingPaymentForOrder_shouldAllowRetry_whenPreviousPaymentFailed() {
        Payment existing = failedPayment();
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(6L)).thenReturn(
            Optional.of(existing)
        );
        service.createPendingPaymentForOrder(order(), codPaymentRequest());

        verify(paymentRepository).save(any());
    }

    @Test
    void getLatestPaymentForOrder_shouldRejectMissingPayment() {
        assertThrows(ResourceNotFoundException.class, () -> service.getLatestPaymentForOrder(6L));
    }

    @Test
    void getLatestPaymentForOrder_shouldReturnLatestPaymentResponse() {
        Payment payment = pendingPayment();
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(6L)).thenReturn(
            Optional.of(payment)
        );
        PaymentResponse response = new PaymentResponse();
        when(paymentConverter.toResponse(payment)).thenReturn(response);

        assertThat(service.getLatestPaymentForOrder(6L)).isSameAs(response);
    }

    @Test
    void processPaymentForOrder_shouldRejectMissingPayment() {
        assertThrows(ResourceNotFoundException.class, () ->
            service.processPaymentForOrder(order())
        );
    }

    @Test
    void processPaymentForOrder_shouldMarkPaymentSuccessfulAndPreserveDeliveryStatus() {
        Order order = order();
        Payment payment = pendingPayment();
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(6L)).thenReturn(
            Optional.of(payment)
        );
        service.processPaymentForOrder(order);

        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(payment.getPaidAt()).isNotNull();
        assertThat(order.getOrderStatus()).isEqualTo(OrderStatus.PENDING);

        verify(paymentRepository, times(1)).save(payment);
    }

    @Test
    void processPaymentForOrder_shouldRejectRepeatedPaymentWithoutSavingAgain() {
        Order order = order();
        Payment payment = pendingPayment();
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(6L)).thenReturn(
            Optional.of(payment)
        );
        service.processPaymentForOrder(order);

        assertThrows(InvalidPaymentStateException.class, () ->
            service.processPaymentForOrder(order)
        );

        verify(paymentRepository, times(1)).save(payment);
    }

    @ParameterizedTest(name = "pending payment amount becomes {0}")
    @ValueSource(strings = { "0", "90" })
    void updatePendingPaymentAmount_shouldUpdatePendingPayment(BigDecimal amount) {
        Payment payment = pendingPayment();
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(6L)).thenReturn(
            Optional.of(payment)
        );
        service.updatePendingPaymentAmount(6L, amount);

        assertThat(payment.getAmount()).isEqualTo(amount);

        verify(paymentRepository).saveAndFlush(payment);
    }

    @Test
    void updatePendingPaymentAmount_shouldRejectSuccessfulPaymentAndPreserveAmount() {
        Payment payment = successfulPayment();
        payment.setAmount(money("90"));
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(6L)).thenReturn(
            Optional.of(payment)
        );

        assertThrows(InvalidPaymentStateException.class, () ->
            service.updatePendingPaymentAmount(6L, money("80"))
        );
        assertThat(payment.getAmount()).isEqualTo(money("90"));
    }

    @ParameterizedTest(name = "amount={0} rejected before payment lookup")
    @NullSource
    @ValueSource(strings = { "-1" })
    void updatePendingPaymentAmount_shouldRejectInvalidAmountBeforePaymentLookup(
        BigDecimal amount
    ) {
        assertThrows(InvalidPaymentAmountException.class, () ->
            service.updatePendingPaymentAmount(6L, amount)
        );

        verifyNoInteractions(paymentRepository);
    }
}
