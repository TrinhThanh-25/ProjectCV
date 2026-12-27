package com.trinhthanh.marketplace.engagement.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.WishlistSupport.listJson;
import static com.trinhthanh.marketplace.testsupport.WishlistSupport.save;
import static com.trinhthanh.marketplace.testsupport.WishlistSupport.saveOk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Saving a Product to the Wishlist (ticket 02, stories 1, 2, 3; NFR 2, 8). */
@IntegrationTest
@AutoConfigureMockMvc
class WishlistAddIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    WishlistAddIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Tokens buyer() throws Exception {
        return AuthSupport.register(mvc, AuthSupport.newEmail(), true);
    }

    @Test
    @DisplayName("Story 1: a saved Product is listed")
    void savesProduct() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        mvc.perform(save(buyer, listed.product())).andExpect(status().isNoContent());
        String body = listJson(mvc, buyer, "");
        assertThat(JsonPath.<List<String>>read(body, "$.content[*].productId"))
                .containsExactly(listed.product().toString());
    }

    @Test
    @DisplayName("Story 2: saving again changes nothing: one item, the same addedAt")
    void savingAgainChangesNothing() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        saveOk(mvc, buyer, listed.product());
        String first = listJson(mvc, buyer, "");
        clock.advance(Duration.ofMinutes(5));
        mvc.perform(save(buyer, listed.product())).andExpect(status().isNoContent());
        String second = listJson(mvc, buyer, "");
        assertThat(JsonPath.<Integer>read(second, "$.content.length()")).isEqualTo(1);
        assertThat(JsonPath.<String>read(second, "$.content[0].addedAt"))
                .isEqualTo(JsonPath.<String>read(first, "$.content[0].addedAt"));
    }

    @Test
    @DisplayName("Story 2: saving a Product that was hidden since it was saved is still 204")
    void savingAgainAfterHidingIs204() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        saveOk(mvc, buyer, listed.product());
        CartSupport.productAction(mvc, listed, "hide");
        mvc.perform(save(buyer, listed.product())).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Story 3: hidden, archived, inactive-Shop and unknown Products all answer the same 404")
    void hiddenArchivedInactiveShopAndUnknownAnswerTheSame404() throws Exception {
        Tokens buyer = buyer();
        Listed hidden = CartSupport.listed(mvc, db, images);
        CartSupport.productAction(mvc, hidden, "hide");
        Listed archived = CartSupport.listed(mvc, db, images);
        CartSupport.productAction(mvc, archived, "archive");
        Listed inactiveShop = CartSupport.listed(mvc, db, images);
        CartSupport.deactivateShop(mvc, inactiveShop.seller());

        String unknown = mvc.perform(save(buyer, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ENGAGEMENT_PRODUCT_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        for (Listed refused : List.of(hidden, archived, inactiveShop)) {
            String body = mvc.perform(save(buyer, refused.product()))
                    .andExpect(status().isNotFound())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            assertThat(withoutInstance(body)).isEqualTo(withoutInstance(unknown));
        }
        assertThat(JsonPath.<Integer>read(listJson(mvc, buyer, ""), "$.content.length()"))
                .isZero();
    }

    @Test
    @DisplayName("Story 22: a Seller saves their own Product like anyone else")
    void sellerSavesOwnProduct() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        mvc.perform(save(listed.seller(), listed.product())).andExpect(status().isNoContent());
        assertThat(JsonPath.<List<String>>read(listJson(mvc, listed.seller(), ""), "$.content[*].productId"))
                .containsExactly(listed.product().toString());
    }

    /** The body with the request path blanked, since each request names its own Product. */
    private static String withoutInstance(String problem) {
        return problem.replaceAll("\"instance\":\"[^\"]*\"", "");
    }

    @Test
    @DisplayName("A path that is not a UUID is 400")
    void malformedIdIs400() throws Exception {
        mvc.perform(save(buyer(), "not-a-uuid")).andExpect(status().isBadRequest());
    }
}
