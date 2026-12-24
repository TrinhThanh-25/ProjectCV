package com.trinhthanh.marketplace.engagement.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.WishlistSupport.list;
import static com.trinhthanh.marketplace.testsupport.WishlistSupport.listJson;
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
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Listing the Wishlist (ticket 02, stories 5, 6, 8; NFR 4, 6, 9, 10). */
@IntegrationTest
@AutoConfigureMockMvc
class WishlistListIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    WishlistListIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Tokens buyer() throws Exception {
        return AuthSupport.register(mvc, AuthSupport.newEmail(), true);
    }

    /** Saves each Product one minute after the one before. */
    private void saveInOrder(Tokens buyer, List<Listed> products) throws Exception {
        for (Listed product : products) {
            saveOk(mvc, buyer, product.product());
            clock.advance(Duration.ofMinutes(1));
        }
    }

    @Test
    @DisplayName("Stories 5, 8 and NFR 4: newest saved first, with exactly the fields a Buyer needs")
    void listsNewestFirstWithFields() throws Exception {
        Listed first = CartSupport.listed(mvc, db, images);
        Listed second = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        saveInOrder(buyer, List.of(first, second));
        String body = listJson(mvc, buyer, "");
        assertThat(JsonPath.<List<String>>read(body, "$.content[*].productId"))
                .containsExactly(second.product().toString(), first.product().toString());
        mvc.perform(list(buyer, ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextCursor").value((Object) null))
                .andExpect(jsonPath("$.content[1].slug").isNotEmpty())
                .andExpect(jsonPath("$.content[1].name").value(org.hamcrest.Matchers.startsWith("Áo")))
                .andExpect(jsonPath("$.content[1].image.urls.md").isNotEmpty())
                .andExpect(jsonPath("$.content[1].minPrice.amount").value("100000"))
                .andExpect(jsonPath("$.content[1].maxPrice.amount").value("100000"))
                .andExpect(jsonPath("$.content[1].shop.id").isNotEmpty())
                .andExpect(jsonPath("$.content[1].shop.slug").isNotEmpty())
                .andExpect(jsonPath("$.content[1].shop.name").isNotEmpty())
                .andExpect(jsonPath("$.content[1].purchasable").value(true))
                .andExpect(jsonPath("$.content[1].unavailableReason").value((Object) null))
                .andExpect(jsonPath("$.content[1].addedAt").isNotEmpty());
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.content[0]").keySet())
                .containsExactlyInAnyOrder(
                        "productId",
                        "slug",
                        "name",
                        "image",
                        "minPrice",
                        "maxPrice",
                        "shop",
                        "purchasable",
                        "unavailableReason",
                        "addedAt");
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.content[0].shop").keySet())
                .containsExactlyInAnyOrder("id", "slug", "name");
    }

    @Test
    @DisplayName("Story 5: a cursor pages through the list, newest first, ending with a null cursor")
    void pagesWithCursor() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        List<Listed> products = List.of(
                CartSupport.listedOf(mvc, seller, images),
                CartSupport.listedOf(mvc, seller, images),
                CartSupport.listedOf(mvc, seller, images));
        Tokens buyer = buyer();
        saveInOrder(buyer, products);
        String page1 = listJson(mvc, buyer, "size=2");
        assertThat(JsonPath.<List<String>>read(page1, "$.content[*].productId"))
                .containsExactly(
                        products.get(2).product().toString(),
                        products.get(1).product().toString());
        String cursor = JsonPath.read(page1, "$.nextCursor");
        assertThat(cursor).isNotBlank();
        String page2 = listJson(mvc, buyer, "size=2&cursor=" + cursor);
        assertThat(JsonPath.<List<String>>read(page2, "$.content[*].productId"))
                .containsExactly(products.get(0).product().toString());
        assertThat(JsonPath.<Object>read(page2, "$.nextCursor")).isNull();
    }

    @Test
    @DisplayName("Story 5: items saved in the same instant keep one order across pages")
    void sameInstantPagesWithoutRepeats() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Tokens buyer = buyer();
        for (int i = 0; i < 3; i++) {
            saveOk(mvc, buyer, CartSupport.listedOf(mvc, seller, images).product());
        }
        String page1 = listJson(mvc, buyer, "size=2");
        String page2 = listJson(mvc, buyer, "size=2&cursor=" + JsonPath.read(page1, "$.nextCursor"));
        List<String> all = new java.util.ArrayList<>(JsonPath.<List<String>>read(page1, "$.content[*].productId"));
        all.addAll(JsonPath.<List<String>>read(page2, "$.content[*].productId"));
        assertThat(all).hasSize(3).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("Story 6: a new Buyer's Wishlist is empty")
    void emptyForNewUser() throws Exception {
        mvc.perform(list(buyer(), ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.nextCursor").value((Object) null));
    }

    @Test
    @DisplayName("Story 8: a price the Seller changed shows at once, as the new range")
    void showsCurrentPrice() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 2);
        Tokens buyer = buyer();
        saveOk(mvc, buyer, listed.product());
        CartSupport.replaceVariant(mvc, listed, 0, "150000", 3);
        CartSupport.replaceVariant(mvc, listed, 1, "90000", 3);
        mvc.perform(list(buyer, ""))
                .andExpect(jsonPath("$.content[0].minPrice.amount").value("90000"))
                .andExpect(jsonPath("$.content[0].maxPrice.amount").value("150000"));
    }

    @Test
    @DisplayName("NFR 6: a size above 100 is 400 VALIDATION_FAILED")
    void sizeAbove100Is400() throws Exception {
        mvc.perform(list(buyer(), "size=101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("NFR 6: a cursor that does not decode is 400 VALIDATION_FAILED")
    void tamperedCursorIs400() throws Exception {
        Tokens buyer = buyer();
        for (String cursor : List.of("garbage", "bm90LWEtY3Vyc29y", "MjAyNi0xMi0yM1QxMDowMDowMFp8bm90LWEtdXVpZA")) {
            mvc.perform(list(buyer, "cursor=" + cursor))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    @DisplayName("NFR 10: the number of queries does not grow with the page")
    void queryCountIsFixed() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed other = CartSupport.listed(mvc, db, images);
        Tokens one = buyer();
        Tokens many = buyer();
        saveOk(mvc, one, CartSupport.listedOf(mvc, seller, images).product());
        saveOk(mvc, many, other.product());
        for (int i = 0; i < 4; i++) {
            saveOk(
                    mvc,
                    many,
                    CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 2)
                            .product());
        }
        assertThat(JsonPath.<Integer>read(listJson(mvc, many, ""), "$.content.length()"))
                .isEqualTo(5);

        int forOne = QueryCounter.count(() -> mvc.perform(list(one, "")).andExpect(status().isOk()));
        int forMany = QueryCounter.count(() -> mvc.perform(list(many, "")).andExpect(status().isOk()));
        assertThat(forMany).isEqualTo(forOne);
    }
}
