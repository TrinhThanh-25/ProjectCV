package com.trinhthanh.marketplace.review.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.ReviewSupport.createReview;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.reviewBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.review.event.ProductRatingChangedEvent;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport.Placed;
import com.trinhthanh.marketplace.testsupport.ReviewSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

/** Writing a Review (reviews ticket 02, stories 8–13 and 15; NFR 3). */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class ReviewCreateIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    ReviewCreateIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Tokens buyer(String email) throws Exception {
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        return buyer;
    }

    private Listed listed() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        return CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1);
    }

    /** A completed Order of one item for this Buyer. Returns the Order item's ID, once the listener has recorded it. */
    private UUID reviewable(Tokens buyer) throws Exception {
        Placed placed = ReviewSupport.received(mvc, buyer, listed());
        Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> pendingCount(buyer) >= 1);
        return Objects.requireNonNull(
                jdbc.queryForObject("select id from order_items where order_id = ?", UUID.class, placed.order()));
    }

    private int pendingCount(Tokens buyer) throws Exception {
        return JsonPath.read(ReviewSupport.pendingJson(mvc, buyer, ""), "$.content.length()");
    }

    private String createOk(Tokens buyer, String body) throws Exception {
        return mvc.perform(createReview(buyer, body))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private String errorCode(Tokens buyer, String body, int status) throws Exception {
        var response = mvc.perform(createReview(buyer, body)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(status);
        return response.getContentAsString();
    }

    @Test
    @DisplayName("Story 8: a review is created with its fields and the item leaves the Pending reviews")
    void createsReviewAndLeavesPending() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID item = reviewable(buyer);
        UUID a = images.confirmedJpeg(buyer);
        UUID b = images.confirmedJpeg(buyer);

        String json = createOk(buyer, reviewBody(item, 4, "  Rất tốt  ", a, b));

        assertThat(JsonPath.<Integer>read(json, "$.rating")).isEqualTo(4);
        assertThat(JsonPath.<String>read(json, "$.comment")).isEqualTo("Rất tốt");
        assertThat(JsonPath.<List<String>>read(json, "$.images[*].id")).containsExactly(a.toString(), b.toString());
        assertThat(JsonPath.<String>read(json, "$.productId")).isNotBlank();
        assertThat(JsonPath.<List<String>>read(json, "$.optionValues")).isNotNull();
        assertThat(JsonPath.<Map<String, Object>>read(json, "$").keySet())
                .containsExactlyInAnyOrder(
                        "id",
                        "productId",
                        "rating",
                        "comment",
                        "images",
                        "reviewer",
                        "optionValues",
                        "createdAt",
                        "updatedAt",
                        "windowEndsAt");
        assertThat(pendingCount(buyer)).isZero();
    }

    @Test
    @DisplayName("Story 9: a rating of 0, 6 or none is 400")
    void ratingOutOfRangeIs400() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID item = reviewable(buyer);
        errorCode(buyer, reviewBody(item, 0), 400);
        errorCode(buyer, reviewBody(item, 6), 400);
        errorCode(buyer, "{\"orderItemId\":\"%s\"}".formatted(item), 400);
    }

    @Test
    @DisplayName("NFR 3: a comment of 2,001 characters is 400, and 2,000 after trimming is fine")
    void longCommentIs400() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID item = reviewable(buyer);
        errorCode(buyer, reviewBody(item, 3, "x".repeat(2001)), 400);
        createOk(buyer, reviewBody(item, 3, "  " + "x".repeat(2000) + "  "));
    }

    @Test
    @DisplayName("Story 9: a blank comment is stored as none")
    void blankCommentIsNull() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID item = reviewable(buyer);
        String json = createOk(buyer, reviewBody(item, 5, "   "));
        assertThat(JsonPath.<Object>read(json, "$.comment")).isNull();
        assertThat(jdbc.queryForObject("select comment from reviews", String.class))
                .isNull();
    }

    @Test
    @DisplayName("Story 10: another User's Image is 422 REVIEW_IMAGE_INVALID")
    void othersImageIs422() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID item = reviewable(buyer);
        UUID others = images.confirmedJpeg(buyer(AuthSupport.newEmail()));
        assertThat(errorCode(buyer, reviewBody(item, 4, "ok", others), 422)).contains("REVIEW_IMAGE_INVALID");
    }

    @Test
    @DisplayName("Story 10: a PENDING Image is 422 REVIEW_IMAGE_INVALID")
    void pendingImageIs422() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID item = reviewable(buyer);
        UUID pending = images.pendingJpeg(buyer);
        assertThat(errorCode(buyer, reviewBody(item, 4, "ok", pending), 422)).contains("REVIEW_IMAGE_INVALID");
    }

    @Test
    @DisplayName("Story 10: a repeated Image is 422 REVIEW_IMAGE_INVALID")
    void repeatedImageIs422() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID item = reviewable(buyer);
        UUID image = images.confirmedJpeg(buyer);
        assertThat(errorCode(buyer, reviewBody(item, 4, "ok", image, image), 422))
                .contains("REVIEW_IMAGE_INVALID");
        assertThat(jdbc.queryForObject("select count(*) from reviews", Integer.class))
                .isZero();
    }

    @Test
    @DisplayName("Story 10: eleven Images are 400")
    void elevenImagesIs400() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID item = reviewable(buyer);
        UUID[] ids = new UUID[11];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = UUID.randomUUID();
        }
        errorCode(buyer, reviewBody(item, 4, "ok", ids), 400);
    }

    @Test
    @DisplayName("Story 11: a second review of the item is 409 REVIEW_ALREADY_EXISTS")
    void secondReviewOfItemIs409() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID item = reviewable(buyer);
        createOk(buyer, reviewBody(item, 5));
        assertThat(errorCode(buyer, reviewBody(item, 1), 409)).contains("REVIEW_ALREADY_EXISTS");
    }

    @Test
    @DisplayName("Story 12: an unknown, someone else's and not-completed item give the same 404 body")
    void unknownOthersAndNotCompletedGiveSame404() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID others = reviewable(buyer(AuthSupport.newEmail()));
        Tokens shopper = buyer(AuthSupport.newEmail());
        Listed listed = listed();
        CartSupport.addOk(mvc, shopper, listed.variant(), 1);
        var order = com.trinhthanh.marketplace.testsupport.OrderSupport.placeOne(
                mvc, shopper, com.trinhthanh.marketplace.testsupport.OrderSupport.address(mvc, shopper));
        UUID notCompleted = jdbc.queryForObject("select id from order_items where order_id = ?", UUID.class, order);

        String unknown = errorCode(buyer, reviewBody(UUID.randomUUID(), 4), 404);
        assertThat(unknown).contains("REVIEW_ORDER_ITEM_NOT_FOUND");
        assertThat(errorCode(buyer, reviewBody(others, 4), 404)).isEqualTo(unknown);
        assertThat(errorCode(shopper, reviewBody(notCompleted, 4), 404)).isEqualTo(unknown);
    }

    @Test
    @DisplayName("Story 13: after the window closes the create is 422 REVIEW_WINDOW_CLOSED")
    void afterWindowIs422() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens buyer = buyer(email);
        UUID item = reviewable(buyer);
        clock.advance(Duration.ofDays(30).plusMinutes(1));
        Tokens later = AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
        assertThat(errorCode(later, reviewBody(item, 4), 422)).contains("REVIEW_WINDOW_CLOSED");
    }

    @Test
    @DisplayName("Story 15: the review shows the Profile at writing time and keeps it after a rename")
    void showsProfileSnapshotAndKeepsItAfterRename() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID item = reviewable(buyer);
        UUID avatar = images.confirmedJpeg(buyer);
        mvc.perform(profile("/api/v1/me/profile", buyer, "{\"displayName\":\"Nguyễn Văn A\"}"))
                .andExpect(status().isOk());
        mvc.perform(profile("/api/v1/me/profile/avatar", buyer, "{\"imageId\":\"%s\"}".formatted(avatar)))
                .andExpect(status().isOk());

        String json = createOk(buyer, reviewBody(item, 5));
        mvc.perform(profile("/api/v1/me/profile", buyer, "{\"displayName\":\"Tên Mới\"}"))
                .andExpect(status().isOk());

        assertThat(JsonPath.<String>read(json, "$.reviewer.displayName")).isEqualTo("Nguyễn Văn A");
        assertThat(JsonPath.<String>read(json, "$.reviewer.avatar.id")).isEqualTo(avatar.toString());
        assertThat(jdbc.queryForObject("select reviewer_name from reviews", String.class))
                .isEqualTo("Nguyễn Văn A");
    }

    @Test
    @DisplayName("Statistics: the Product's totals count the review")
    void statisticsCountTheReview() throws Exception {
        Tokens buyer = buyer(AuthSupport.newEmail());
        UUID item = reviewable(buyer);
        createOk(buyer, reviewBody(item, 4));
        assertThat(stat("rating_sum")).isEqualTo(4L);
        assertThat(stat("rating_count")).isEqualTo(1L);
        assertThat(stat("stars_4")).isEqualTo(1L);
        assertThat(stat("stars_5")).isZero();
        assertThat(stat("version")).isZero();
    }

    private long stat(String column) {
        return Objects.requireNonNull(
                jdbc.queryForObject("select " + column + " from product_rating_stats", Long.class));
    }

    @Test
    @DisplayName("Event: the create publishes the Product's new totals and version")
    void publishesRatingSnapshot(ApplicationEvents events) throws Exception {
        Tokens first = buyer(AuthSupport.newEmail());
        Tokens second = buyer(AuthSupport.newEmail());
        UUID item = reviewable(first);
        createOk(first, reviewBody(item, 5));
        // Another Buyer of another Product leaves this Product's totals alone.
        createOk(second, reviewBody(reviewable(second), 2));

        List<ProductRatingChangedEvent> published =
                events.stream(ProductRatingChangedEvent.class).toList();
        assertThat(published).hasSize(2);
        assertThat(published.getFirst().ratingSum()).isEqualTo(5);
        assertThat(published.getFirst().ratingCount()).isEqualTo(1);
        assertThat(published.getFirst().version()).isZero();
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder profile(
            String path, Tokens buyer, String body) {
        return put(path)
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }
}
