package com.trinhthanh.marketplace.review.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.ReviewSupport.editBody;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.editReview;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.reviewed;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.review.event.ProductRatingChangedEvent;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.ReviewSupport.Reviewed;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

/** Editing a Review (reviews ticket 06, stories 23–27; NFR 7). */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class ReviewEditIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    ReviewEditIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Listed listed() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        return CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1);
    }

    private String edit(Tokens buyer, String reviewId, String body, int status) throws Exception {
        var response =
                mvc.perform(editReview(buyer, reviewId, body)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(status);
        return response.getContentAsString();
    }

    private String statistics(UUID product) throws Exception {
        return mvc.perform(get("/api/v1/products/" + product + "/review-statistics"))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    @DisplayName("Story 23: an edit replaces rating, comment and photos whole")
    void replacesWholeReview() throws Exception {
        Reviewed r = reviewed(mvc, jdbc, listed(), 5, "old", 2);
        String id = JsonPath.read(r.json(), "$.id");
        UUID fresh = images.confirmedJpeg(r.buyer());

        String json = edit(r.buyer(), id, editBody(2, "  new  ", fresh), 200);

        assertThat(JsonPath.<String>read(json, "$.id")).isEqualTo(id);
        assertThat(JsonPath.<Integer>read(json, "$.rating")).isEqualTo(2);
        assertThat(JsonPath.<String>read(json, "$.comment")).isEqualTo("new");
        assertThat(JsonPath.<List<String>>read(json, "$.images[*].id")).containsExactly(fresh.toString());
        assertThat(jdbc.queryForObject("select image_count from reviews", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from review_images", Integer.class))
                .isEqualTo(1);
        assertThat(edit(r.buyer(), id, "{\"rating\":3}", 200)).contains("\"images\":[]");
    }

    @Test
    @DisplayName("Story 23: the Product's statistics follow a changed rating")
    void statisticsFollow() throws Exception {
        Listed listed = listed();
        Reviewed r = reviewed(mvc, jdbc, listed, 5, "x", 0);
        reviewed(mvc, jdbc, listed, 4, "y", 0);

        edit(r.buyer(), JsonPath.read(r.json(), "$.id"), editBody(1, "x"), 200);

        String stats = statistics(listed.product());
        assertThat(JsonPath.<Double>read(stats, "$.average")).isEqualTo(2.5);
        assertThat(JsonPath.<Integer>read(stats, "$.count")).isEqualTo(2);
        assertThat(JsonPath.<Integer>read(stats, "$.breakdown.5")).isZero();
        assertThat(JsonPath.<Integer>read(stats, "$.breakdown.4")).isEqualTo(1);
        assertThat(JsonPath.<Integer>read(stats, "$.breakdown.1")).isEqualTo(1);
    }

    @Test
    @DisplayName("Event: a rating change publishes the new totals, a kept rating publishes nothing")
    void publishesOnlyOnRatingChange(ApplicationEvents events) throws Exception {
        Reviewed r = reviewed(mvc, jdbc, listed(), 5, "x", 0);
        String id = JsonPath.read(r.json(), "$.id");
        long before = events.stream(ProductRatingChangedEvent.class).count();

        edit(r.buyer(), id, editBody(5, "same rating"), 200);
        assertThat(events.stream(ProductRatingChangedEvent.class).count()).isEqualTo(before);

        edit(r.buyer(), id, editBody(3, "lower"), 200);
        List<ProductRatingChangedEvent> published =
                events.stream(ProductRatingChangedEvent.class).toList();
        assertThat(published).hasSize((int) before + 1);
        assertThat(published.getLast().ratingSum()).isEqualTo(3);
        assertThat(published.getLast().ratingCount()).isEqualTo(1);
        assertThat(published.getLast().version()).isEqualTo(1);
    }

    @Test
    @DisplayName("A plain repeat of the same PUT gives the same 200 body and changes the statistics once")
    void repeatedEditGivesSameResult() throws Exception {
        Listed listed = listed();
        Reviewed r = reviewed(mvc, jdbc, listed, 5, "x", 1);
        String id = JsonPath.read(r.json(), "$.id");
        String body = editBody(2, "again", images.confirmedJpeg(r.buyer()));

        String first = edit(r.buyer(), id, body, 200);
        String second = edit(r.buyer(), id, body, 200);

        assertThat(second).isEqualTo(first);
        assertThat(JsonPath.<Double>read(statistics(listed.product()), "$.average"))
                .isEqualTo(2.0);
        assertThat(jdbc.queryForObject("select rating_sum from product_rating_stats", Long.class))
                .isEqualTo(2L);
        assertThat(jdbc.queryForObject("select version from product_rating_stats", Long.class))
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("Story 24: after the window closes the edit is 422 REVIEW_WINDOW_CLOSED and the review is unchanged")
    void afterWindowIs422() throws Exception {
        Reviewed r = reviewed(mvc, jdbc, listed(), 5, "keep", 0);
        String id = JsonPath.read(r.json(), "$.id");
        clock.advance(Duration.ofDays(30).plusMinutes(1));
        Tokens later = AuthSupport.loginMobile(mvc, r.email(), AuthSupport.PASSWORD);

        assertThat(edit(later, id, editBody(1, "late"), 422)).contains("REVIEW_WINDOW_CLOSED");

        assertThat(jdbc.queryForObject("select rating from reviews", Integer.class))
                .isEqualTo(5);
        assertThat(jdbc.queryForObject("select comment from reviews", String.class))
                .isEqualTo("keep");
    }

    @Test
    @DisplayName("Story 25: someone else's and an unknown review give the same 404 body")
    void othersAndUnknownGiveSame404() throws Exception {
        Reviewed r = reviewed(mvc, jdbc, listed(), 5, "x", 0);
        Reviewed stranger = reviewed(mvc, jdbc, listed(), 4, "y", 0);

        String unknown = edit(r.buyer(), UUID.randomUUID().toString(), editBody(1, "z"), 404);
        assertThat(unknown).contains("REVIEW_NOT_FOUND");
        String others = edit(stranger.buyer(), JsonPath.read(r.json(), "$.id"), editBody(1, "z"), 404);
        // The bodies differ only in `instance`, the path they were asked for.
        assertThat(others.replaceAll("\"instance\":\"[^\"]*\"", ""))
                .isEqualTo(unknown.replaceAll("\"instance\":\"[^\"]*\"", ""));
        assertThat(jdbc.queryForObject("select count(*) from reviews where rating = 1", Integer.class))
                .isZero();
    }

    @Test
    @DisplayName("Story 26: an edit refreshes the name and avatar on the review")
    void refreshesProfileSnapshot() throws Exception {
        Reviewed r = reviewed(mvc, jdbc, listed(), 5, "x", 0);
        UUID avatar = images.confirmedJpeg(r.buyer());
        mvc.perform(profile("/api/v1/me/profile", r.buyer(), "{\"displayName\":\"Tên Mới\"}"));
        mvc.perform(profile("/api/v1/me/profile/avatar", r.buyer(), "{\"imageId\":\"%s\"}".formatted(avatar)));

        String json = edit(r.buyer(), JsonPath.read(r.json(), "$.id"), editBody(5, "x"), 200);

        assertThat(JsonPath.<String>read(json, "$.reviewer.displayName")).isEqualTo("Tên Mới");
        assertThat(JsonPath.<String>read(json, "$.reviewer.avatar.id")).isEqualTo(avatar.toString());
    }

    @Test
    @DisplayName("Story 27: a rating of 0, 6 or none is 400")
    void ratingOutOfRangeIs400() throws Exception {
        Reviewed r = reviewed(mvc, jdbc, listed(), 5, "x", 0);
        String id = JsonPath.read(r.json(), "$.id");
        edit(r.buyer(), id, editBody(0, "x"), 400);
        edit(r.buyer(), id, editBody(6, "x"), 400);
        edit(r.buyer(), id, "{\"comment\":\"x\"}", 400);
    }

    @Test
    @DisplayName("Story 27: another User's Image is 422 REVIEW_IMAGE_INVALID and the review is unchanged")
    void othersImageIs422() throws Exception {
        Reviewed r = reviewed(mvc, jdbc, listed(), 5, "x", 1);
        Reviewed other = reviewed(mvc, jdbc, listed(), 4, "y", 1);
        UUID others = jdbc.queryForObject(
                "select image_id from review_images ri join reviews rv on rv.id = ri.review_id where rv.rating = 4",
                UUID.class);

        String body = edit(r.buyer(), JsonPath.read(r.json(), "$.id"), editBody(1, "x", others), 422);

        assertThat(body).contains("REVIEW_IMAGE_INVALID");
        assertThat(jdbc.queryForObject("select count(*) from reviews where rating = 5", Integer.class))
                .isEqualTo(1);
        assertThat(other.buyer()).isNotNull();
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder profile(
            String path, Tokens buyer, String body) {
        return put(path)
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }
}
