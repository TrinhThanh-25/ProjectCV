package com.example.demo.idempotency;

import static org.assertj.core.api.Assertions.*;

import com.example.demo.cart.dto.request.ChangeCartItemVariantRequest;
import com.example.demo.cart.dto.request.UpdateCartItemQuantityRequest;
import com.example.demo.cart.service.CartService;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.cart.CartFixtures;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.user.UserFixtures;
import com.example.demo.idempotency.application.IdempotencyExecutor;
import com.example.demo.idempotency.application.ProtectedOperation;
import com.example.demo.idempotency.response.SnapshotSerializer;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CartIdempotencyConcurrencyServiceIT extends ServiceIntegrationSupport {
    @Autowired IdempotencyExecutor engine;
    @Autowired SnapshotSerializer snapshots;
    @Autowired CartService service;
    Long buyer, source, target;

    @BeforeEach void fixtures() {
        buyer = new UserFixtures(entityManager, transactionManager).user();
        var products = new ProductFixtures(entityManager, transactionManager);
        var carts = new CartFixtures(entityManager, transactionManager);
        Long cart = carts.cart(buyer);
        source = carts.item(cart, products.catalog().variantId(), 2, true);
        target = products.catalog().variantId();
    }

    @Test void quantityWaitsForVariantCommitThenUsesTheSurvivingSource() throws Exception {
        contend(false);
        assertThat(jdbc.queryForObject("select quantity from cart_items where id=?", Integer.class, source)).isEqualTo(4);
        assertThat(jdbc.queryForObject("select count(*) from idempotency_records", Long.class)).isEqualTo(1);
    }

    @Test void differentKeyVariantCommandsSerializeThroughTheExistingCartLock() throws Exception {
        contend(true);
        assertThat(jdbc.queryForObject("select quantity from cart_items where id=?", Integer.class, source)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from idempotency_records", Long.class)).isEqualTo(2);
    }

    private void contend(boolean secondVariant) throws Exception {
        var mutated = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Future<?> owner = pool.submit(() -> engine.execute(buyer, ProtectedOperation.CHANGE_VARIANT,
                List.of("variant-owner"), Map.of("itemId", source, "targetProductVariantId", target), () -> {}, () -> {
                    var response = service.changeCartItemVariant(buyer, source, variant());
                    mutated.countDown();
                    if (!release.await(20, TimeUnit.SECONDS)) throw new AssertionError("Owner gate expired");
                    return snapshots.snapshot(200, response, Map.of());
                }));
            assertThat(mutated.await(15, TimeUnit.SECONDS)).isTrue();
            Future<?> contender = pool.submit(() -> {
                if (secondVariant) {
                    return engine.execute(buyer, ProtectedOperation.CHANGE_VARIANT, List.of("variant-other"),
                        Map.of("itemId", source, "targetProductVariantId", target), () -> {},
                        () -> snapshots.snapshot(200, service.changeCartItemVariant(buyer, source, variant()), Map.of()));
                }
                var request = new UpdateCartItemQuantityRequest(); request.setQuantity(4);
                return service.updateCartItemQuantity(buyer, source, request);
            });
            try {
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
                boolean waiting = false;
                while (System.nanoTime() < deadline) {
                    if (jdbc.queryForObject("select count(*) from pg_stat_activity where datname=current_database() and wait_event_type='Lock' and query ilike '%carts%'", Long.class) > 0) {
                        waiting = true; break;
                    }
                    Thread.onSpinWait();
                }
                assertThat(waiting).as("Contender reaches the existing Cart database lock").isTrue();
                assertThat(contender.isDone()).isFalse();
            } finally { release.countDown(); }
            owner.get(15, TimeUnit.SECONDS);
            contender.get(15, TimeUnit.SECONDS);
        }
        assertThat(jdbc.queryForObject("select product_variant_id from cart_items where id=?", Long.class, source)).isEqualTo(target);
    }

    private ChangeCartItemVariantRequest variant() {
        var request = new ChangeCartItemVariantRequest(); request.setTargetProductVariantId(target); return request;
    }
}
