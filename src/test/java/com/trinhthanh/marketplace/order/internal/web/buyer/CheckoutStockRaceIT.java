package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Checkouts racing for Stock (ticket 01, NFR 8; contended writes: the {@code available >= :q} guard and the lock order
 * of {@code InventoryApi.reserve}).
 */
@IntegrationTest
@AutoConfigureMockMvc
class CheckoutStockRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CheckoutStockRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    /** A verified Buyer with an Address, and the checkout to run once the race starts. */
    private Callable<Integer> buyerCheckingOut(List<UUID> variantsInCartOrder) throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        for (UUID variant : variantsInCartOrder) {
            addOk(mvc, buyer, variant, 1);
        }
        UUID address = OrderSupport.address(mvc, buyer);
        return () -> mvc.perform(OrderSupport.checkout(buyer, address))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("Six Buyers racing for the last 3 units give 3 checkouts, and stock never goes below zero")
    void moreBuyersThanUnitsNeverOversell() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        List<Callable<Integer>> checkouts = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            checkouts.add(buyerCheckingOut(List.of(listed.variant())));
        }

        // when
        List<Integer> statuses = RaceSupport.raceAll(checkouts);

        // then: a loser is refused by the reservation guard (409) or already sees the stock gone (422)
        assertThat(statuses.stream().filter(status -> status == 201)).hasSize(3);
        assertThat(statuses).allMatch(status -> status == 201 || status == 409 || status == 422);
        String variant = listed.variant().toString();
        assertThat(IdentityDb.count(jdbc, "select available from stocks where variant_id = ?::uuid", variant))
                .isZero();
        assertThat(IdentityDb.count(jdbc, "select reserved from stocks where variant_id = ?::uuid", variant))
                .isEqualTo(3);
        assertThat(IdentityDb.count(jdbc, "select count(*) from reservations")).isEqualTo(3);
        assertThat(IdentityDb.count(jdbc, "select count(*) from orders")).isEqualTo(3);
    }

    @Test
    @DisplayName("Checkouts holding the same two Shops' Variants in opposite Cart order all succeed without deadlock")
    void opposingCartOrdersDontDeadlock() throws Exception {
        // given
        Listed first = CartSupport.listed(mvc, db, images);
        Listed second = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, first, 0, 50);
        CartSupport.setOnHand(mvc, second, 0, 50);
        List<Callable<Integer>> checkouts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            checkouts.add(buyerCheckingOut(
                    i % 2 == 0
                            ? List.of(first.variant(), second.variant())
                            : List.of(second.variant(), first.variant())));
        }

        // when
        List<Integer> statuses = RaceSupport.raceAll(checkouts);

        // then
        assertThat(statuses).containsOnly(201);
        assertThat(IdentityDb.count(jdbc, "select count(*) from orders")).isEqualTo(16);
        assertThat(IdentityDb.count(jdbc, "select coalesce(sum(reserved), 0) from stocks"))
                .isEqualTo(16);
    }
}
