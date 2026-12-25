package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.IDEMPOTENCY_KEY;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.buyNowBody;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.codBody;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.unkeyedCheckout;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** The {@code Idempotency-Key} on buy now (buy-now ticket 01, story 5; NFR 3). */
@IntegrationTest
@AutoConfigureMockMvc
class BuyNowIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    BuyNowIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("Story 5: a retry with the same key answers the first Checkout, and one Order exists")
    void replayAnswersTheFirstCheckout() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        String body = buyNowBody(OrderSupport.address(mvc, buyer), listed.variant(), 1, null, null);
        String key = UUID.randomUUID().toString();

        MockHttpServletResponse first = mvc.perform(unkeyedCheckout(buyer, body).header(IDEMPOTENCY_KEY, key))
                .andReturn()
                .getResponse();
        MockHttpServletResponse retry = mvc.perform(unkeyedCheckout(buyer, body).header(IDEMPOTENCY_KEY, key))
                .andReturn()
                .getResponse();

        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(retry.getStatus()).isEqualTo(201);
        assertThat(retry.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(JsonPath.<String>read(retry.getContentAsString(), "$.id"))
                .isEqualTo(JsonPath.<String>read(first.getContentAsString(), "$.id"));
        assertThat(IdentityDb.count(jdbc, "select count(*) from orders")).isEqualTo(1);
        assertThat(IdentityDb.count(jdbc, "select count(*) from reservations")).isEqualTo(1);
    }

    @Test
    @DisplayName("NFR 3: one key reused with a cart body is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH")
    void keyReusedWithCartBodyIs422() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 1);
        UUID address = OrderSupport.address(mvc, buyer);
        String key = UUID.randomUUID().toString();
        mvc.perform(unkeyedCheckout(buyer, buyNowBodyOf(address, listed)).header(IDEMPOTENCY_KEY, key));

        MockHttpServletResponse reused = mvc.perform(
                        unkeyedCheckout(buyer, codBody(address)).header(IDEMPOTENCY_KEY, key))
                .andReturn()
                .getResponse();

        assertThat(reused.getStatus()).isEqualTo(422);
        assertThat(JsonPath.<String>read(reused.getContentAsString(), "$.code"))
                .isEqualTo("IDEMPOTENCY_KEY_PAYLOAD_MISMATCH");
        assertThat(IdentityDb.count(jdbc, "select count(*) from orders")).isEqualTo(1);
    }

    private static String buyNowBodyOf(UUID address, Listed listed) {
        return buyNowBody(address, listed.variant(), 1, null, null);
    }
}
