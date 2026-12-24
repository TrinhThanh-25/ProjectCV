package com.trinhthanh.marketplace.payment.internal.service;

import com.trinhthanh.marketplace.payment.api.NewPaymentLine;
import com.trinhthanh.marketplace.payment.api.OrderPayment;
import com.trinhthanh.marketplace.payment.api.PaymentApi;
import com.trinhthanh.marketplace.payment.api.PaymentLineStatus;
import com.trinhthanh.marketplace.payment.api.PaymentMethod;
import com.trinhthanh.marketplace.payment.api.PaymentSummary;
import com.trinhthanh.marketplace.payment.internal.entity.Payment;
import com.trinhthanh.marketplace.payment.internal.repository.PaymentRepository;
import java.time.Clock;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Payment writes run in the caller's transaction, so a Payment exists only if its Checkout does. */
@Service
class PaymentService implements PaymentApi {

    private final PaymentRepository payments;
    private final Clock clock;

    PaymentService(PaymentRepository payments, Clock clock) {
        this.payments = payments;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void collect(UUID orderId) {
        payments.collect(orderId, clock.instant(), PaymentLineStatus.PAID.name(), PaymentLineStatus.UNPAID.name());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void voidLine(UUID orderId) {
        payments.voidLine(orderId, clock.instant(), PaymentLineStatus.VOIDED.name(), PaymentLineStatus.UNPAID.name());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public PaymentSummary create(UUID checkoutId, PaymentMethod method, List<NewPaymentLine> lines) {
        Payment payment = payments.save(Payment.of(
                checkoutId,
                method,
                lines.stream()
                        .map(line -> new Payment.Line(line.orderId(), line.amount()))
                        .toList()));
        return new PaymentSummary(
                payment.getId(),
                payment.getMethod(),
                payment.getAmount(),
                payment.getLines().stream()
                        .map(line -> new PaymentSummary.Line(line.getOrderId(), line.getAmount(), line.getStatus()))
                        .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, OrderPayment> lines(Collection<UUID> orderIds) {
        Map<UUID, OrderPayment> lines = new HashMap<>();
        if (!orderIds.isEmpty()) {
            for (Object[] row : payments.linesOf(orderIds)) {
                lines.put((UUID) row[0], new OrderPayment((PaymentMethod) row[1], (PaymentLineStatus) row[2]));
            }
        }
        return lines;
    }
}
