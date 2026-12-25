package com.trinhthanh.marketplace.review.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.OrderSupport.IDEMPOTENCY_KEY;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.reviewBody;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.unkeyedCreateReview;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport.Placed;
import com.trinhthanh.marketplace.testsupport.ReviewSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The required {@code Idempotency-Key} on writing a Review (reviews ticket 03, story 14, NFR 8). */
@IntegrationTest
@AutoConfigureMockMvc
class ReviewIdempotencyIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    ReviewIdempotencyIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private record Ready(Tokens buyer, UUID item) {}

    private Ready reviewable() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Placed placed = ReviewSupport.received(
                mvc, buyer, CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1));
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .until(() ->
                        JsonPath.<Integer>read(ReviewSupport.pendingJson(mvc, buyer, ""), "$.content.length()") == 1);
        UUID item = Objects.requireNonNull(
                jdbc.queryForObject("select id from order_items where order_id = ?", UUID.class, placed.order()));
        return new Ready(buyer, item);
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    private long reviews() {
        return IdentityDb.count(jdbc, "select count(*) from reviews");
    }

    private void assertHeaderError(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.code"))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.errors[0].field"))
                .isEqualTo(IDEMPOTENCY_KEY);
        assertThat(reviews()).isZero();
    }

    @Test
    @DisplayName("Story 14: a retry with the same key answers the first Review, and one review exists")
    void retryReplaysTheSameReview() throws Exception {
        Ready ready = reviewable();
        String body = reviewBody(ready.item(), 4);
        String key = UUID.randomUUID().toString();

        MockHttpServletResponse first =
                send(unkeyedCreateReview(ready.buyer(), body).header(IDEMPOTENCY_KEY, key));
        MockHttpServletResponse retry =
                send(unkeyedCreateReview(ready.buyer(), body).header(IDEMPOTENCY_KEY, key));

        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(retry.getStatus()).isEqualTo(201);
        assertThat(retry.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(reviews()).isEqualTo(1);
        assertThat(IdentityDb.count(jdbc, "select rating_count from product_rating_stats"))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Story 14: a create without a key is 400 VALIDATION_FAILED on the header and writes nothing")
    void missingKeyIs400() throws Exception {
        Ready ready = reviewable();

        assertHeaderError(send(unkeyedCreateReview(ready.buyer(), reviewBody(ready.item(), 4))));
    }

    @Test
    @DisplayName("Story 14: a key that is not a UUID is 400 VALIDATION_FAILED on the header and writes nothing")
    void malformedKeyIs400() throws Exception {
        Ready ready = reviewable();

        MockHttpServletResponse response = send(
                unkeyedCreateReview(ready.buyer(), reviewBody(ready.item(), 4)).header(IDEMPOTENCY_KEY, "not-a-uuid"));

        assertHeaderError(response);
        assertThat(response.getContentAsString()).doesNotContain("not-a-uuid");
    }

    @Test
    @DisplayName("Story 14: a blank key is 400 VALIDATION_FAILED on the header and writes nothing")
    void blankKeyIs400() throws Exception {
        Ready ready = reviewable();

        assertHeaderError(send(
                unkeyedCreateReview(ready.buyer(), reviewBody(ready.item(), 4)).header(IDEMPOTENCY_KEY, " ")));
    }

    @Test
    @DisplayName("The same key with another body is 422 IDEMPOTENCY_KEY_PAYLOAD_MISMATCH")
    void differentBodyIs422() throws Exception {
        Ready ready = reviewable();
        String key = UUID.randomUUID().toString();
        assertThat(send(unkeyedCreateReview(ready.buyer(), reviewBody(ready.item(), 4))
                                .header(IDEMPOTENCY_KEY, key))
                        .getStatus())
                .isEqualTo(201);

        MockHttpServletResponse other = send(
                unkeyedCreateReview(ready.buyer(), reviewBody(ready.item(), 2)).header(IDEMPOTENCY_KEY, key));

        assertThat(other.getStatus()).isEqualTo(422);
        assertThat(JsonPath.<String>read(other.getContentAsString(), "$.code"))
                .isEqualTo("IDEMPOTENCY_KEY_PAYLOAD_MISMATCH");
        assertThat(reviews()).isEqualTo(1);
    }
}
