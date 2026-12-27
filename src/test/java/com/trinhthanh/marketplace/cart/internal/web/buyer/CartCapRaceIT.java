package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.add;
import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Parallel adds of new Variants to a Cart of 99 (ticket 01, NFR 7; contended write: the 100-item cap). */
@IntegrationTest
@AutoConfigureMockMvc
class CartCapRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CartCapRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("Parallel adds of more new Variants than the gap leave exactly 100 items")
    void parallelAddsStopAtHundred() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        UUID image = images.confirmedJpeg(seller);
        List<UUID> variants = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            variants.addAll(CartSupport.withVariants(mvc, seller, image, 20).variants());
        }
        variants.addAll(CartSupport.withVariants(mvc, seller, image, 6).variants());
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        for (int i = 0; i < 99; i++) {
            addOk(mvc, buyer, variants.get(i), 1);
        }
        List<Callable<Integer>> adds = new ArrayList<>();
        for (UUID variant : variants.subList(99, 105)) {
            adds.add(() -> mvc.perform(add(buyer, variant, 1))
                    .andReturn()
                    .getResponse()
                    .getStatus());
        }
        List<Integer> statuses = RaceSupport.raceAll(adds);
        assertThat(statuses.stream().filter(status -> status == 200)).hasSize(1);
        assertThat(statuses.stream().filter(status -> status == 422)).hasSize(5);
        assertThat(Objects.requireNonNull(jdbc.queryForObject(
                        "select count(*) from cart_items where user_id = ?::uuid", Integer.class, db.userId(email))))
                .isEqualTo(100);
    }
}
