package com.example.demo.fixture.order;

import static com.example.demo.testdata.common.UniqueTestData.unique;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.fixture.catalog.ProductFixtures.Catalog;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.common.JpaFixtureSupport;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.order.entity.Checkout;
import com.example.demo.order.entity.Order;
import com.example.demo.order.entity.OrderItem;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.shop.entity.Shop;
import com.example.demo.user.entity.User;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.Hibernate;
import org.springframework.transaction.PlatformTransactionManager;

public final class OrderFixtures extends JpaFixtureSupport {

    public OrderFixtures(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        super(entityManager, transactionManager);
    }

    public record Purchase(
        Long userId,
        Catalog catalog,
        Long checkoutId,
        Long orderId,
        Long itemId
    ) {}

    public Purchase purchase(Long userId, Catalog catalog, OrderStatus status) {
        return persistFixture(() -> {
            Instant placed = Instant.now().minus(1, ChronoUnit.HOURS);
            Checkout checkout = Checkout.builder()
                .user(entityManager.getReference(User.class, userId))
                .placedAt(placed)
                .payableTotal(new BigDecimal("190"))
                .build();
            Order order = Order.builder()
                .checkout(checkout)
                .shop(entityManager.getReference(Shop.class, catalog.shopId()))
                .orderNumber(unique("order_"))
                .placedAt(placed)
                .orderStatus(status)
                .merchandiseTotal(new BigDecimal("200"))
                .discountTotal(new BigDecimal("20"))
                .shippingFee(BigDecimal.TEN)
                .payableTotal(new BigDecimal("190"))
                .recipientNameSnapshot("Alice")
                .recipientPhoneSnapshot("0901234567")
                .deliveryAddressSnapshot("123 Test Street")
                .build();
            OrderItem item = OrderItem.builder()
                .order(order)
                .productVariant(
                    entityManager.getReference(ProductVariant.class, catalog.variantId())
                )
                .productNameSnapshot("Historical product")
                .variantOptionsSnapshot("Old option")
                .unitPriceSnapshot(new BigDecimal("100"))
                .quantity(2)
                .lineTotal(new BigDecimal("200"))
                .build();
            checkout.setOrders(new ArrayList<>(List.of(order)));
            order.setOrderItems(new ArrayList<>(List.of(item)));
            entityManager.persist(checkout);
            entityManager.persist(order);
            entityManager.persist(item);
            return new Purchase(userId, catalog, checkout.getId(), order.getId(), item.getId());
        });
    }

    public Purchase purchase(OrderStatus status) {
        Long user = new UserFixtures(entityManager, transactionManager).user();
        Catalog catalog = new ProductFixtures(entityManager, transactionManager).catalog();
        return purchase(user, catalog, status);
    }

    /** Prepare a detached service argument, without wrapping the service call in a test transaction. */
    public Order orderEntity(Long orderId) {
        return persistFixture(() -> {
            Order order = entityManager.find(Order.class, orderId);
            Hibernate.initialize(order.getShop());
            Hibernate.initialize(order.getCheckout().getUser());
            return order;
        });
    }

    public Checkout checkoutEntity(Long checkoutId) {
        return persistFixture(() -> {
            Checkout checkout = entityManager.find(Checkout.class, checkoutId);
            Hibernate.initialize(checkout.getUser());
            Hibernate.initialize(checkout.getOrders());
            checkout.getOrders().forEach(order -> Hibernate.initialize(order.getCheckout()));
            return checkout;
        });
    }
}
