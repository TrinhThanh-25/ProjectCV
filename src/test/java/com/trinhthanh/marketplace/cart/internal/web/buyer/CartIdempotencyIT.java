package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.add;
import static com.trinhthanh.marketplace.testsupport.CartSupport.firstItem;
import static com.trinhthanh.marketplace.testsupport.CartSupport.select;
import static com.trinhthanh.marketplace.testsupport.CartSupport.selectAll;
import static com.trinhthanh.marketplace.testsupport.CartSupport.setQuantity;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.response;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.seen;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The Idempotency-Key on the Cart endpoints: one replay test per write endpoint. */
@IntegrationTest
@AutoConfigureMockMvc
class CartIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CartIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("A same-key add sent twice adds once and answers the same 200")
    void addReplaysAndAddsOnce() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        MockHttpServletRequestBuilder request = keyed(add(buyer, listed.variant(), 1), "cart-add");
        List<MockHttpServletResponse> responses = List.of(response(mvc, request), response(mvc, request));
        assertThat(responses.get(0).getStatus()).isEqualTo(200);
        assertThat(seen(responses.get(1))).isEqualTo(seen(responses.get(0)));
        assertThat(jdbc.queryForList(
                        "select quantity from cart_items where user_id = ?::uuid", Integer.class, db.userId(email)))
                .containsExactly(1);
    }

    /** Sends the request twice with one key: the replay answers what the first did, so the second never sees a 404. */
    private void replays(
            java.util.function.BiFunction<Tokens, java.util.UUID, MockHttpServletRequestBuilder> write, int status)
            throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        CartSupport.addOk(mvc, buyer, listed.variant(), 1);
        MockHttpServletRequestBuilder request = keyed(write.apply(buyer, firstItem(mvc, buyer)), "cart-write");
        List<MockHttpServletResponse> responses = List.of(response(mvc, request), response(mvc, request));
        assertThat(responses.get(0).getStatus()).isEqualTo(status);
        assertThat(seen(responses.get(1))).isEqualTo(seen(responses.get(0)));
    }

    @Test
    @DisplayName("A same-key quantity change replays")
    void quantityReplays() throws Exception {
        replays((b, id) -> setQuantity(b, id, 2), 200);
    }

    @Test
    @DisplayName("A same-key remove replays: the second send is not a 404")
    void removeReplays() throws Exception {
        replays(CartSupport::remove, 204);
    }

    @Test
    @DisplayName("A same-key item selection replays")
    void selectItemReplays() throws Exception {
        replays((b, id) -> select(b, id, false), 200);
    }

    @Test
    @DisplayName("A same-key select-all replays")
    void selectAllReplays() throws Exception {
        replays((b, id) -> selectAll(b, false), 200);
    }

    @Test
    @DisplayName("A same-key variant change replays")
    void variantChangeReplays() throws Exception {
        Tokens seller = com.trinhthanh.marketplace.testsupport.SellerSupport.registerSellerWithShop(
                mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 2);
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        CartSupport.addOk(mvc, buyer, listed.variants().get(0), 1);
        MockHttpServletRequestBuilder request = keyed(
                CartSupport.changeVariant(
                        buyer, firstItem(mvc, buyer), listed.variants().get(1)),
                "cart-variant");
        List<MockHttpServletResponse> responses = List.of(response(mvc, request), response(mvc, request));
        assertThat(responses.get(0).getStatus()).isEqualTo(200);
        assertThat(seen(responses.get(1))).isEqualTo(seen(responses.get(0)));
    }
}
