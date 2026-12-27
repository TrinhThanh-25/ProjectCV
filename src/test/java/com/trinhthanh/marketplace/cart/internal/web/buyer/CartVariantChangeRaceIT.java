package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.add;
import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.changeVariant;
import static com.trinhthanh.marketplace.testsupport.CartSupport.firstItem;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** A switch racing adds of the target Variant (ticket 03, NFR 7; contended write: {@code (user_id, variant_id)}). */
@IntegrationTest
@AutoConfigureMockMvc
class CartVariantChangeRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CartVariantChangeRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("A switch to L racing adds of L leaves one L item")
    void switchRacingAddLeavesOneItem() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 2);
        UUID m = listed.variants().get(0);
        UUID l = listed.variants().get(1);
        CartSupport.setOnHand(mvc, listed, 1, 50);
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        addOk(mvc, buyer, m, 1);
        UUID itemId = firstItem(mvc, buyer);
        List<Callable<Integer>> tasks = new ArrayList<>();
        tasks.add(() -> mvc.perform(changeVariant(buyer, itemId, l))
                .andReturn()
                .getResponse()
                .getStatus());
        for (int i = 0; i < 4; i++) {
            tasks.add(() ->
                    mvc.perform(add(buyer, l, 1)).andReturn().getResponse().getStatus());
        }
        assertThat(RaceSupport.raceAll(tasks)).containsOnly(200);
        assertThat(jdbc.queryForObject(
                        "select count(*) from cart_items where user_id = ?::uuid and variant_id = ?::uuid",
                        Integer.class,
                        db.userId(email),
                        l))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "select count(*) from cart_items where user_id = ?::uuid and variant_id = ?::uuid",
                        Integer.class,
                        db.userId(email),
                        m))
                .isZero();
    }
}
