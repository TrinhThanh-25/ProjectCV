package com.trinhthanh.marketplace.payment.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What {@code order} may ask of {@code payment}. Every write joins the caller's transaction and fails without one. */
public interface PaymentApi {

    /** Creates the Checkout's Payment with one {@code UNPAID} line per Order. Its amount is the sum of the lines. */
    PaymentSummary create(UUID checkoutId, PaymentMethod method, List<NewPaymentLine> lines);

    /** Each listed Order's method and line status, in one query. An Order with no line is absent. */
    Map<UUID, OrderPayment> lines(Collection<UUID> orderIds);

    /** Marks the Order's {@code UNPAID} line {@code VOIDED}, as when its Order is cancelled. Does nothing if it is not unpaid. */
    void voidLine(UUID orderId);

    /** Marks the Order's {@code UNPAID} line {@code PAID}, as when a COD Order is received. Does nothing if it is not unpaid. */
    void collect(UUID orderId);
}
