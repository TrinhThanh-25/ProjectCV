package com.trinhthanh.marketplace.cart.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.cartJson;
import static com.trinhthanh.marketplace.testsupport.CartSupport.getCart;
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
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Viewing the Cart (ticket 01, stories 2, 3, 4, 5, 10; NFR 4, 10). */
@IntegrationTest
@AutoConfigureMockMvc
class CartViewIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;

    CartViewIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
    }

    private Tokens buyer() throws Exception {
        return AuthSupport.register(mvc, AuthSupport.newEmail(), true);
    }

    @Test
    @DisplayName("Story 2: items are grouped by Shop, each with the fields a Buyer needs")
    void groupsItemsByShopWithTheirFields() throws Exception {
        Listed first = CartSupport.listed(mvc, db, images);
        Listed second = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, first.variant(), 2);
        clock.advance(Duration.ofMinutes(1));
        addOk(mvc, buyer, second.variant(), 1);
        mvc.perform(getCart(buyer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops.length()").value(2))
                .andExpect(jsonPath("$.shops[1].name").isNotEmpty())
                .andExpect(jsonPath("$.shops[1].slug").isNotEmpty())
                .andExpect(jsonPath("$.shops[1].items[0].productId")
                        .value(first.product().toString()))
                .andExpect(jsonPath("$.shops[1].items[0].productName").value(org.hamcrest.Matchers.startsWith("Áo")))
                .andExpect(jsonPath("$.shops[1].items[0].productSlug").isNotEmpty())
                .andExpect(jsonPath("$.shops[1].items[0].optionValues.length()").value(0))
                .andExpect(jsonPath("$.shops[1].items[0].image.urls.md").isNotEmpty())
                .andExpect(jsonPath("$.shops[1].items[0].unitPrice.amount").value("100000"))
                .andExpect(jsonPath("$.shops[1].items[0].lineTotal.amount").value("200000"))
                .andExpect(jsonPath("$.shops[1].items[0].availableQuantity").value(3))
                .andExpect(jsonPath("$.shops[1].items[0].purchasable").value(true))
                .andExpect(jsonPath("$.shops[1].items[0].unavailableReason").value((Object) null))
                .andExpect(jsonPath("$.shops[1].items[0].addedAt").isNotEmpty());
    }

    @Test
    @DisplayName("Story 2: an item shows its option values in Option order")
    void showsOptionValues() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 2);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variants().get(1), 1);
        mvc.perform(getCart(buyer))
                .andExpect(jsonPath("$.shops[0].items[0].optionValues[0]").value("S1"));
    }

    @Test
    @DisplayName("Story 3: the newest Shop and the newest item come first")
    void newestAddedFirst() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed a = CartSupport.listedOf(mvc, seller, images);
        Listed b = CartSupport.listedOf(mvc, seller, images);
        Listed other = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, a.variant(), 1);
        clock.advance(Duration.ofMinutes(1));
        addOk(mvc, buyer, other.variant(), 1);
        clock.advance(Duration.ofMinutes(1));
        addOk(mvc, buyer, b.variant(), 1);
        String cart = cartJson(mvc, buyer);
        assertThat(JsonPath.<String>read(cart, "$.shops[0].items[0].variantId"))
                .isEqualTo(b.variant().toString());
        assertThat(JsonPath.<String>read(cart, "$.shops[0].items[1].variantId"))
                .isEqualTo(a.variant().toString());
        assertThat(JsonPath.<String>read(cart, "$.shops[1].items[0].variantId"))
                .isEqualTo(other.variant().toString());
    }

    @Test
    @DisplayName("Story 3: adding more of an item does not move it or change when it was added")
    void addingMoreKeepsPlace() throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed a = CartSupport.listedOf(mvc, seller, images);
        Listed b = CartSupport.listedOf(mvc, seller, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, a.variant(), 1);
        String addedAt = JsonPath.read(cartJson(mvc, buyer), "$.shops[0].items[0].addedAt");
        clock.advance(Duration.ofMinutes(1));
        addOk(mvc, buyer, b.variant(), 1);
        clock.advance(Duration.ofMinutes(1));
        addOk(mvc, buyer, a.variant(), 1);
        String cart = cartJson(mvc, buyer);
        assertThat(JsonPath.<String>read(cart, "$.shops[0].items[0].variantId"))
                .isEqualTo(b.variant().toString());
        assertThat(JsonPath.<String>read(cart, "$.shops[0].items[1].addedAt")).isEqualTo(addedAt);
        assertThat(JsonPath.<Integer>read(cart, "$.shops[0].items[1].quantity")).isEqualTo(2);
    }

    @Test
    @DisplayName("Story 4: the totals cover only the selected, purchasable items")
    void totalsCoverSelectedPurchasableItems() throws Exception {
        Listed one = CartSupport.listed(mvc, db, images);
        Listed two = CartSupport.listed(mvc, db, images);
        Listed three = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, one.variant(), 2);
        addOk(mvc, buyer, two.variant(), 1);
        addOk(mvc, buyer, three.variant(), 3);
        CartSupport.productAction(mvc, three, "hide"); // still selected, no longer purchasable
        mvc.perform(getCart(buyer))
                .andExpect(jsonPath("$.selectedCount").value(2))
                .andExpect(jsonPath("$.selectedQuantity").value(3))
                .andExpect(jsonPath("$.merchandiseTotal.amount").value("300000"));
        String cart = cartJson(mvc, buyer);
        assertThat(JsonPath.<List<String>>read(cart, "$.shops[*].subtotal.amount"))
                .containsExactlyInAnyOrder("200000", "100000", "0");
    }

    @Test
    @DisplayName("Story 5: a new User has an empty Cart with zero totals")
    void emptyCartForNewUser() throws Exception {
        mvc.perform(getCart(buyer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shops.length()").value(0))
                .andExpect(jsonPath("$.selectedCount").value(0))
                .andExpect(jsonPath("$.selectedQuantity").value(0))
                .andExpect(jsonPath("$.merchandiseTotal.amount").value("0"));
    }

    @Test
    @DisplayName("Story 10: the Cart shows the Variant's current price and line total")
    void showsCurrentPrice() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 2);
        CartSupport.replaceVariant(mvc, listed, 0, "120000", 3);
        mvc.perform(getCart(buyer))
                .andExpect(jsonPath("$.shops[0].items[0].unitPrice.amount").value("120000"))
                .andExpect(jsonPath("$.shops[0].items[0].lineTotal.amount").value("240000"))
                .andExpect(jsonPath("$.merchandiseTotal.amount").value("240000"));
    }

    @Test
    @DisplayName("NFR 4: the response carries no SKU, stock, Seller or status field")
    void responseHasNoPrivateFields() throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = buyer();
        addOk(mvc, buyer, listed.variant(), 1);
        String cart = cartJson(mvc, buyer);
        assertThat(JsonPath.<Map<String, Object>>read(cart, "$").keySet())
                .isEqualTo(Set.of(
                        "shops",
                        "selectedCount",
                        "selectedQuantity",
                        "merchandiseTotal",
                        "platformVoucher",
                        "wallet",
                        "shopDiscountTotal",
                        "platformDiscount",
                        "subtotal"));
        assertThat(JsonPath.<Map<String, Object>>read(cart, "$.shops[0]").keySet())
                .isEqualTo(Set.of("shopId", "name", "slug", "items", "subtotal", "voucher", "vouchers"));
        assertThat(JsonPath.<Map<String, Object>>read(cart, "$.shops[0].items[0]")
                        .keySet())
                .isEqualTo(Set.of(
                        "itemId",
                        "variantId",
                        "productId",
                        "productName",
                        "productSlug",
                        "optionValues",
                        "image",
                        "unitPrice",
                        "lineTotal",
                        "quantity",
                        "availableQuantity",
                        "selected",
                        "purchasable",
                        "unavailableReason",
                        "addedAt"));
    }

    @Test
    @DisplayName("NFR 10: the Cart takes the same number of queries for 1 item and for 10 items in 3 Shops")
    void queryCountIsFixed() throws Exception {
        Listed single = CartSupport.listed(mvc, db, images);
        Tokens one = buyer();
        addOk(mvc, one, single.variant(), 1);

        Tokens many = buyer();
        for (int count : new int[] {4, 3, 3}) {
            Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
            for (var variant : CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), count)
                    .variants()) {
                addOk(mvc, many, variant, 1);
            }
        }
        assertThat(JsonPath.<Integer>read(cartJson(mvc, many), "$.shops.length()"))
                .isEqualTo(3);

        int forOne = QueryCounter.count(() -> mvc.perform(getCart(one)).andExpect(status().isOk()));
        int forMany = QueryCounter.count(() -> mvc.perform(getCart(many)).andExpect(status().isOk()));
        assertThat(forMany).isEqualTo(forOne);
    }
}
