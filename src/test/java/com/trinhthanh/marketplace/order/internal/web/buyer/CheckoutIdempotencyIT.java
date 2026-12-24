package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.IDEMPOTENCY_KEY;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The required {@code Idempotency-Key} on checkout (ticket 02, story 10, NFR 9). */
@IntegrationTest
@AutoConfigureMockMvc
class CheckoutIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CheckoutIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    /** A verified Buyer with one selected unit of a new Product in the Cart. */
    private Tokens buyerReadyToCheckOut() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 1);
        return buyer;
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    private long checkouts() {
        return IdentityDb.count(jdbc, "select count(*) from checkouts");
    }

    private void assertHeaderError(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.code"))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.errors[0].field"))
                .isEqualTo(IDEMPOTENCY_KEY);
        assertThat(checkouts()).isZero();
    }

    @Test
    @DisplayName("Story 10: a retry with the same key answers the first Checkout, and one Checkout exists")
    void retryReplaysTheSameCheckout() throws Exception {
        // given
        Tokens buyer = buyerReadyToCheckOut();
        String body = codBody(OrderSupport.address(mvc, buyer));
        String key = UUID.randomUUID().toString();

        // when
        MockHttpServletResponse first = send(unkeyedCheckout(buyer, body).header(IDEMPOTENCY_KEY, key));
        MockHttpServletResponse retry = send(unkeyedCheckout(buyer, body).header(IDEMPOTENCY_KEY, key));

        // then
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(retry.getStatus()).isEqualTo(201);
        assertThat(JsonPath.<String>read(retry.getContentAsString(), "$.id"))
                .isEqualTo(JsonPath.<String>read(first.getContentAsString(), "$.id"));
        assertThat(retry.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(checkouts()).isEqualTo(1);
        assertThat(IdentityDb.count(jdbc, "select count(*) from orders")).isEqualTo(1);
        assertThat(IdentityDb.count(jdbc, "select count(*) from reservations")).isEqualTo(1);
    }

    @Test
    @DisplayName("Story 10: a checkout without a key is 400 VALIDATION_FAILED on the header and places nothing")
    void missingKeyIs400() throws Exception {
        Tokens buyer = buyerReadyToCheckOut();

        assertHeaderError(send(unkeyedCheckout(buyer, codBody(OrderSupport.address(mvc, buyer)))));
    }

    @Test
    @DisplayName("Story 10: a key that is not a UUID is 400 VALIDATION_FAILED on the header and places nothing")
    void malformedKeyIs400() throws Exception {
        Tokens buyer = buyerReadyToCheckOut();

        MockHttpServletResponse response = send(unkeyedCheckout(buyer, codBody(OrderSupport.address(mvc, buyer)))
                .header(IDEMPOTENCY_KEY, "not-a-uuid"));

        assertHeaderError(response);
        assertThat(response.getContentAsString()).doesNotContain("not-a-uuid");
    }

    @Test
    @DisplayName("Story 10: a blank key is 400 VALIDATION_FAILED on the header and places nothing")
    void blankKeyIs400() throws Exception {
        Tokens buyer = buyerReadyToCheckOut();

        assertHeaderError(send(unkeyedCheckout(buyer, codBody(OrderSupport.address(mvc, buyer)))
                .header(IDEMPOTENCY_KEY, " ")));
    }

    @Test
    @DisplayName("The same key with another body is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH")
    void differentBodyIs422() throws Exception {
        // given a Checkout placed under a key
        Tokens buyer = buyerReadyToCheckOut();
        String key = UUID.randomUUID().toString();
        assertThat(send(unkeyedCheckout(buyer, codBody(OrderSupport.address(mvc, buyer)))
                                .header(IDEMPOTENCY_KEY, key))
                        .getStatus())
                .isEqualTo(201);

        // when the key comes back with another Address
        MockHttpServletResponse other = send(unkeyedCheckout(buyer, codBody(OrderSupport.address(mvc, buyer)))
                .header(IDEMPOTENCY_KEY, key));

        // then
        assertThat(other.getStatus()).isEqualTo(422);
        assertThat(JsonPath.<String>read(other.getContentAsString(), "$.code"))
                .isEqualTo("IDEMPOTENCY_KEY_PAYLOAD_MISMATCH");
        assertThat(checkouts()).isEqualTo(1);
    }
}
