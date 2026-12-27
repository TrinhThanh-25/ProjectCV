package com.trinhthanh.marketplace.review.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.ReviewSupport.reviewedBy;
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
import com.trinhthanh.marketplace.testsupport.ReviewSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** My reviews (reviews ticket 04, story 16; NFR 3, 9). */
@IntegrationTest
@AutoConfigureMockMvc
class MyReviewListIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    MyReviewListIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Listed listed() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        return CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 1);
    }

    private record Buyer(Tokens tokens, String email) {}

    private Buyer buyer() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        return new Buyer(tokens, email);
    }

    /** The Buyer reviews one new Product per rating, oldest first; returns the Review IDs in that order. */
    private List<String> review(Buyer buyer, int... ratings) throws Exception {
        List<String> ids = new ArrayList<>();
        for (int rating : ratings) {
            String json = reviewedBy(mvc, jdbc, buyer.tokens(), buyer.email(), listed(), rating, "ok " + rating, 1)
                    .json();
            ids.add(JsonPath.read(json, "$.id"));
        }
        return ids;
    }

    private String list(Buyer buyer, String query) throws Exception {
        return mvc.perform(get(ReviewSupport.REVIEWS + (query.isEmpty() ? "" : "?" + query))
                        .header(HttpHeaders.AUTHORIZATION, buyer.tokens().bearer()))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private int listStatus(Buyer buyer, String query) throws Exception {
        return mvc.perform(get(ReviewSupport.REVIEWS + "?" + query)
                        .header(HttpHeaders.AUTHORIZATION, buyer.tokens().bearer()))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    @Test
    @DisplayName("Story 16: my reviews come newest first across pages, every field shown")
    void newestFirstAcrossPages() throws Exception {
        Buyer buyer = buyer();
        List<String> oldestFirst = review(buyer, 5, 4, 3);

        String first = list(buyer, "size=2");
        String cursor = JsonPath.read(first, "$.nextCursor");
        String second = list(buyer, "size=2&cursor=" + cursor);

        assertThat(JsonPath.<List<String>>read(first, "$.content[*].id"))
                .containsExactly(oldestFirst.get(2), oldestFirst.get(1));
        assertThat(JsonPath.<List<String>>read(second, "$.content[*].id")).containsExactly(oldestFirst.get(0));
        assertThat(JsonPath.<Object>read(second, "$.nextCursor")).isNull();
        assertThat(JsonPath.<Map<String, Object>>read(first, "$.content[0]").keySet())
                .containsExactlyInAnyOrder(
                        "id", "rating", "comment", "images", "createdAt", "updatedAt", "windowEndsAt", "product");
        assertThat(JsonPath.<Integer>read(first, "$.content[0].rating")).isEqualTo(3);
        assertThat(JsonPath.<String>read(first, "$.content[0].comment")).isEqualTo("ok 3");
        assertThat(JsonPath.<Integer>read(first, "$.content[0].images.length()"))
                .isEqualTo(1);
        assertThat(JsonPath.<Map<String, Object>>read(first, "$.content[0].product")
                        .keySet())
                .containsExactlyInAnyOrder("id", "name", "optionValues", "image");
        assertThat(JsonPath.<String>read(first, "$.content[0].product.name")).startsWith("Áo ");
        assertThat(JsonPath.<String>read(first, "$.content[0].product.image.urls.md"))
                .isNotBlank();
    }

    @Test
    @DisplayName("NFR 3: a size above 100 is 400")
    void sizeAbove100Is400() throws Exception {
        assertThat(listStatus(buyer(), "size=101")).isEqualTo(400);
    }

    @Test
    @DisplayName("Story 16: a tampered cursor is 400 VALIDATION_FAILED")
    void tamperedCursorIs400() throws Exception {
        Buyer buyer = buyer();
        assertThat(listStatus(buyer, "cursor=not-a-cursor")).isEqualTo(400);
        assertThat(JsonPath.<String>read(list(buyer, "cursor=not-a-cursor"), "$.code"))
                .isEqualTo("VALIDATION_FAILED");
    }

    @Test
    @DisplayName("Story 16: another Buyer sees none of my reviews")
    void anotherBuyerSeesNone() throws Exception {
        Buyer mine = buyer();
        review(mine, 5);

        assertThat(JsonPath.<Integer>read(list(buyer(), ""), "$.content.length()"))
                .isZero();
        assertThat(JsonPath.<Integer>read(list(mine, ""), "$.content.length()")).isEqualTo(1);
    }

    @Test
    @DisplayName("NFR 9: the number of statements does not grow with the page")
    void queryCountIsFixed() throws Exception {
        Buyer one = buyer();
        review(one, 5);
        Buyer many = buyer();
        review(many, 5, 4, 3);

        int forOne = QueryCounter.count(() -> list(one, ""));
        int forMany = QueryCounter.count(() -> list(many, ""));

        assertThat(forMany).isEqualTo(forOne);
    }
}
