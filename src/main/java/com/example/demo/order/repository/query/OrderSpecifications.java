package com.example.demo.order.repository.query;

import com.example.demo.common.validation.FilterParameters;
import com.example.demo.order.dto.request.OrderFilter;
import com.example.demo.order.entity.Order;
import com.example.demo.order.enums.*;
import com.example.demo.payment.entity.Payment;

import jakarta.persistence.criteria.*;

import org.springframework.data.jpa.domain.Specification;

import java.util.*;

public final class OrderSpecifications {
    private OrderSpecifications() {}

    public static Specification<Order> scoped(Long userId, OrderFilter f, OrderTab countTab) {
        return (r, q, b) -> {
            var p = new ArrayList<Predicate>();
            p.add(b.equal(r.get("checkout").get("user").get("id"), userId));
            if (f.getShopId() != null) p.add(b.equal(r.get("shop").get("id"), f.getShopId()));
            if (f.getPlacedFrom() != null)
                p.add(
                        b.greaterThanOrEqualTo(
                                r.get("placedAt"), FilterParameters.start(f.getPlacedFrom())));
            if (f.getPlacedTo() != null)
                p.add(b.lessThan(r.get("placedAt"), FilterParameters.end(f.getPlacedTo())));
            var latest = q.subquery(Long.class);
            var px = latest.from(Payment.class);
            latest.select(b.max(px.get("id"))).where(b.equal(px.get("order"), r));
            var waiting = q.subquery(Long.class);
            var pay = waiting.from(Payment.class);
            waiting.select(pay.get("id"))
                    .where(
                            b.equal(pay.get("id"), latest),
                            b.equal(pay.get("paymentMethod").as(String.class), "MOMO"),
                            pay.get("paymentStatus").as(String.class).in("PENDING", "FAILED"));
            Predicate await =
                    b.and(
                            b.equal(r.get("orderStatus").as(String.class), "PENDING"),
                            b.exists(waiting));
            if (f.getPaymentStatus() != null) {
                var s = q.subquery(Long.class);
                var x = s.from(Payment.class);
                s.select(x.get("id"))
                        .where(
                                b.equal(x.get("id"), latest),
                                b.equal(x.get("paymentStatus"), f.getPaymentStatus()));
                p.add(b.exists(s));
            }
            OrderTab tab = countTab == null ? f.getTab() : countTab;
            if (countTab == null && !f.getStatus().isEmpty())
                p.add(r.get("orderStatus").in(f.getStatus()));
            if (tab != null)
                switch (tab) {
                    case AWAITING_PAYMENT -> p.add(await);
                    case AWAITING_SHIPMENT ->
                            p.add(
                                    b.and(
                                            r.get("orderStatus")
                                                    .as(String.class)
                                                    .in("PENDING", "CONFIRMED", "PROCESSING"),
                                            b.not(await)));
                    case IN_TRANSIT -> p.add(b.equal(r.get("orderStatus"), OrderStatus.SHIPPED));
                    case AWAITING_RECEIPT_CONFIRMATION ->
                            p.add(b.equal(r.get("orderStatus"), OrderStatus.DELIVERED));
                    case COMPLETED -> p.add(b.equal(r.get("orderStatus"), OrderStatus.COMPLETED));
                    default -> {}
                }
            return b.and(p.toArray(Predicate[]::new));
        };
    }
}
