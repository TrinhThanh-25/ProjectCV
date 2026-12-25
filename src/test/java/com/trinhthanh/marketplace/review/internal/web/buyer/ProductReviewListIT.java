package com.trinhthanh.marketplace.review.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.ReviewSupport.reviewed;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.ReviewSupport.Reviewed;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** A Product's reviews, read publicly (reviews ticket 04, stories 17, 18, 20; NFR 1, 2, 3, 9). */
@IntegrationTest
@AutoConfigureMockMvc
class ProductReviewListIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    ProductReviewListIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Listed listed() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        return CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1);
    }

    /** Three Buyers review the Product, in order; returns their Review IDs oldest first. */
    private List<String> threeReviews(Listed listed) throws Exception {
        return List.of(
                JsonPath.read(reviewed(mvc, jdbc, listed, 5, "one", 1).json(), "$.id"),
                JsonPath.read(reviewed(mvc, jdbc, listed, 4, "two", 0).json(), "$.id"),
                JsonPath.read(reviewed(mvc, jdbc, listed, 4, "three", 0).json(), "$.id"));
    }

    /** The public list, with no token. */
    private int status(UUID product, String query) throws Exception {
        return mvc.perform(get("/api/v1/products/" + product + "/reviews" + (query.isEmpty() ? "" : "?" + query)))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    private String list(UUID product, String query) throws Exception {
        return mvc.perform(get("/api/v1/products/" + product + "/reviews" + (query.isEmpty() ? "" : "?" + query)))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    @DisplayName("Story 17 / NFR 1: anyone reads the list newest first, with no ID of a User or an Order")
    void publicListNewestFirst() throws Exception {
        Listed listed = listed();
        List<String> oldestFirst = threeReviews(listed);

        String json = list(listed.product(), "");

        assertThat(JsonPath.<List<String>>read(json, "$.content[*].id"))
                .containsExactly(oldestFirst.get(2), oldestFirst.get(1), oldestFirst.get(0));
        assertThat(JsonPath.<Map<String, Object>>read(json, "$.content[2]").keySet())
                .containsExactlyInAnyOrder(
                        "id", "rating", "comment", "images", "reviewer", "optionValues", "createdAt", "updatedAt");
        assertThat(JsonPath.<Map<String, Object>>read(json, "$.content[2].reviewer")
                        .keySet())
                .containsExactlyInAnyOrder("displayName", "avatar");
        assertThat(JsonPath.<Integer>read(json, "$.content[2].images.length()")).isEqualTo(1);
        assertThat(JsonPath.<Integer>read(json, "$.content[2].rating")).isEqualTo(5);
        assertThat(JsonPath.<String>read(json, "$.content[2].comment")).isEqualTo("one");
    }

    @Test
    @DisplayName("Story 17: pages follow the cursor without a gap or a repeat")
    void pagesWithCursor() throws Exception {
        Listed listed = listed();
        List<String> oldestFirst = threeReviews(listed);

        String first = list(listed.product(), "size=2");
        String second = list(listed.product(), "size=2&cursor=" + JsonPath.<String>read(first, "$.nextCursor"));

        assertThat(JsonPath.<List<String>>read(first, "$.content[*].id"))
                .containsExactly(oldestFirst.get(2), oldestFirst.get(1));
        assertThat(JsonPath.<List<String>>read(second, "$.content[*].id")).containsExactly(oldestFirst.get(0));
        assertThat(JsonPath.<Object>read(second, "$.nextCursor")).isNull();
    }

    @Test
    @DisplayName("NFR 3: a size above 100 is 400")
    void sizeAbove100Is400() throws Exception {
        assertThat(status(UUID.randomUUID(), "size=101")).isEqualTo(400);
    }

    @Test
    @DisplayName("Story 17: an unknown parameter is 400 VALIDATION_FAILED")
    void unknownParameterIs400() throws Exception {
        assertThat(status(UUID.randomUUID(), "colour=red")).isEqualTo(400);
        assertThat(JsonPath.<String>read(list(UUID.randomUUID(), "colour=red"), "$.code"))
                .isEqualTo("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Story 17: a tampered cursor is 400 VALIDATION_FAILED")
    void tamperedCursorIs400() throws Exception {
        assertThat(status(UUID.randomUUID(), "cursor=not-a-cursor")).isEqualTo(400);
    }

    @Test
    @DisplayName("Story 18: a Product with no reviews and an unknown Product give an empty page")
    void noReviewsAndUnknownProductGiveEmpty() throws Exception {
        String own = list(listed().product(), "");
        String unknown = list(UUID.randomUUID(), "");

        for (String json : List.of(own, unknown)) {
            assertThat(JsonPath.<Integer>read(json, "$.content.length()")).isZero();
            assertThat(JsonPath.<Object>read(json, "$.nextCursor")).isNull();
        }
    }

    @Test
    @DisplayName("Story 20: reviews stay when the Product is archived and the reviewer is Suspended")
    void archivedProductAndSuspendedReviewerStay() throws Exception {
        Listed listed = listed();
        Reviewed reviewed = reviewed(mvc, jdbc, listed, 5, "stays", 0);
        String before = list(listed.product(), "");

        CartSupport.productAction(mvc, listed, "archive");
        db.suspend(reviewed.email());

        assertThat(list(listed.product(), "")).isEqualTo(before);
        assertThat(JsonPath.<Integer>read(before, "$.content.length()")).isEqualTo(1);
    }

    @Test
    @DisplayName("NFR 9: the number of statements does not grow with the page")
    void queryCountIsFixed() throws Exception {
        Listed one = listed();
        reviewed(mvc, jdbc, one, 5, "a", 1);
        Listed many = listed();
        threeReviews(many);

        int forOne = QueryCounter.count(() -> list(one.product(), ""));
        int forMany = QueryCounter.count(() -> list(many.product(), ""));

        assertThat(forMany).isEqualTo(forOne);
    }

    @Test
    @DisplayName("Story 28: rating=5&rating=4 keeps those stars and drops the rest, newest first")
    void ratingFilterKeepsChosenStars() throws Exception {
        Listed listed = listed();
        String five = JsonPath.read(reviewed(mvc, jdbc, listed, 5, "a", 0).json(), "$.id");
        reviewed(mvc, jdbc, listed, 2, "b", 0);
        String four = JsonPath.read(reviewed(mvc, jdbc, listed, 4, "c", 0).json(), "$.id");

        assertThat(JsonPath.<List<String>>read(list(listed.product(), "rating=5&rating=4"), "$.content[*].id"))
                .containsExactly(four, five);
        assertThat(JsonPath.<List<Integer>>read(list(listed.product(), "rating=2"), "$.content[*].rating"))
                .containsExactly(2);
    }

    @Test
    @DisplayName("Story 28: a rating of 0, 6 or text is 400 VALIDATION_FAILED")
    void ratingZeroIs400() throws Exception {
        for (String bad : List.of("rating=0", "rating=6", "rating=x", "rating=4&rating=0")) {
            assertThat(status(UUID.randomUUID(), bad)).as(bad).isEqualTo(400);
        }
        assertThat(JsonPath.<String>read(list(UUID.randomUUID(), "rating=0"), "$.code"))
                .isEqualTo("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Story 29: withImages=true keeps only reviews with a photo, and pages through them")
    void withImagesKeepsReviewsWithPhotos() throws Exception {
        Listed listed = listed();
        String older = JsonPath.read(reviewed(mvc, jdbc, listed, 5, "a", 1).json(), "$.id");
        reviewed(mvc, jdbc, listed, 5, "b", 0);
        String newer = JsonPath.read(reviewed(mvc, jdbc, listed, 3, "c", 2).json(), "$.id");

        String first = list(listed.product(), "withImages=true&size=1");
        String second =
                list(listed.product(), "withImages=true&size=1&cursor=" + JsonPath.<String>read(first, "$.nextCursor"));

        assertThat(JsonPath.<List<String>>read(first, "$.content[*].id")).containsExactly(newer);
        assertThat(JsonPath.<List<String>>read(second, "$.content[*].id")).containsExactly(older);
        assertThat(JsonPath.<List<String>>read(list(listed.product(), "withImages=false"), "$.content[*].id"))
                .hasSize(3);
        assertThat(status(listed.product(), "withImages=maybe")).isEqualTo(400);
    }
}
