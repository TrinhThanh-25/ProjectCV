package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static com.trinhthanh.marketplace.testsupport.CartSupport.getCart;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.checkout;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** COD checkout (order-lifecycle ticket 01, stories 1–9; NFR 2, 7, 10). */
@IntegrationTest
@AutoConfigureMockMvc
class CheckoutIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CheckoutIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private int orderCount() {
        return IdentityDb.count(jdbc, "select count(*) from orders");
    }

    @Test
    @DisplayName("Story 1: selected Variants of two Shops become one Checkout, two awaiting Orders and a COD Payment")
    void splitsIntoOneOrderPerShop() throws Exception {
        // given
        Listed first = CartSupport.listed(mvc, db, images);
        Listed second = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, first.variant(), 1);
        addOk(mvc, buyer, second.variant(), 1);
        UUID address = OrderSupport.address(mvc, buyer);

        // when
        String body = mvc.perform(checkout(buyer, address))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.orders.length()").value(2))
                .andExpect(jsonPath("$.orders[0].status").value("AWAITING_CONFIRMATION"))
                .andExpect(jsonPath("$.orders[1].status").value("AWAITING_CONFIRMATION"))
                .andExpect(jsonPath("$.payment.method").value("COD"))
                .andExpect(jsonPath("$.payment.lines.length()").value(2))
                .andExpect(jsonPath("$.payment.lines[0].status").value("UNPAID"))
                .andExpect(jsonPath("$.payment.lines[1].status").value("UNPAID"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        List<String> shops = JsonPath.read(body, "$.orders[*].shopId");
        assertThat(shops).hasSize(2).doesNotHaveDuplicates();
        List<String> orderIds = JsonPath.read(body, "$.orders[*].id");
        List<String> lineOrderIds = JsonPath.read(body, "$.payment.lines[*].orderId");
        assertThat(lineOrderIds).containsExactlyInAnyOrderElementsOf(orderIds);
        assertThat(IdentityDb.count(jdbc, "select count(*) from checkouts")).isEqualTo(1);
    }

    @Test
    @DisplayName("Story 2: merchandise, the configured shipping fee, payable and the Payment amount add up")
    void totalsAddUp() throws Exception {
        // given: 2 × 100000 and 3 × 25000 in one Shop
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 2);
        CartSupport.replaceVariant(mvc, listed, 1, "25000", 3);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variants().get(0), 2);
        addOk(mvc, buyer, listed.variants().get(1), 3);

        // when / then
        mvc.perform(checkout(buyer, OrderSupport.address(mvc, buyer)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orders.length()").value(1))
                .andExpect(jsonPath("$.orders[0].merchandiseTotal.amount").value("275000"))
                .andExpect(jsonPath("$.orders[0].merchandiseTotal.currency").value("VND"))
                .andExpect(jsonPath("$.orders[0].shippingFee.amount").value("30000"))
                .andExpect(jsonPath("$.orders[0].payableTotal.amount").value("305000"))
                .andExpect(jsonPath("$.payment.amount.amount").value("305000"))
                .andExpect(jsonPath("$.payment.lines[0].amount.amount").value("305000"));
    }

    @Test
    @DisplayName("Story 3: each Order copies the Address and each item's name, options, Image, price and quantity")
    void ordersCopyAddressAndItems() throws Exception {
        // given
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 2);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variants().get(1), 2);
        String cart = CartSupport.cartJson(mvc, buyer);
        String cartImage = JsonPath.read(cart, "$.shops[0].items[0].image.id");
        String productName = JsonPath.read(cart, "$.shops[0].items[0].productName");

        // when / then
        mvc.perform(checkout(buyer, OrderSupport.address(mvc, buyer)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orders[0].recipient.name").value(OrderSupport.RECIPIENT))
                .andExpect(jsonPath("$.orders[0].recipient.phone").value(OrderSupport.PHONE))
                .andExpect(jsonPath("$.orders[0].recipient.addressLine").value(OrderSupport.LINE))
                .andExpect(jsonPath("$.orders[0].items.length()").value(1))
                .andExpect(jsonPath("$.orders[0].items[0].variantId")
                        .value(listed.variants().get(1).toString()))
                .andExpect(jsonPath("$.orders[0].items[0].productId")
                        .value(listed.product().toString()))
                .andExpect(jsonPath("$.orders[0].items[0].productName").value(productName))
                .andExpect(jsonPath("$.orders[0].items[0].optionValues[0]").value("S1"))
                .andExpect(jsonPath("$.orders[0].items[0].image.id").value(cartImage))
                .andExpect(jsonPath("$.orders[0].items[0].image.urls.md").isNotEmpty())
                .andExpect(jsonPath("$.orders[0].items[0].unitPrice.amount").value("100000"))
                .andExpect(jsonPath("$.orders[0].items[0].quantity").value(2))
                .andExpect(jsonPath("$.orders[0].items[0].lineTotal.amount").value("200000"));
    }

    @Test
    @DisplayName(
            "Story 4: checked-out stock is held: another Buyer sees less available, the Seller's On-hand is unchanged")
    void reservesStock() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 2);

        // when
        OrderSupport.checkoutOk(mvc, buyer, OrderSupport.address(mvc, buyer));

        // then
        Tokens other = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        addOk(mvc, other, listed.variant(), 1);
        mvc.perform(getCart(other))
                .andExpect(jsonPath("$.shops[0].items[0].availableQuantity").value(3));
        mvc.perform(get("/api/v1/seller/products/" + listed.product())
                        .header(HttpHeaders.AUTHORIZATION, listed.seller().bearer()))
                .andExpect(jsonPath("$.variants[0].onHand").value(5));
    }

    @Test
    @DisplayName("Story 5: the checked-out items leave the Cart and the unselected one stays")
    void removesCheckedOutItemsOnly() throws Exception {
        // given: three items, the oldest unselected
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        Listed listed = CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), 3);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variants().get(0), 1);
        UUID kept = CartSupport.firstItem(mvc, buyer);
        addOk(mvc, buyer, listed.variants().get(1), 1);
        addOk(mvc, buyer, listed.variants().get(2), 1);
        mvc.perform(CartSupport.select(buyer, kept, false));

        // when
        OrderSupport.checkoutOk(mvc, buyer, OrderSupport.address(mvc, buyer));

        // then
        mvc.perform(getCart(buyer))
                .andExpect(jsonPath("$.shops.length()").value(1))
                .andExpect(jsonPath("$.shops[0].items.length()").value(1))
                .andExpect(jsonPath("$.shops[0].items[0].itemId").value(kept.toString()));
    }

    @Test
    @DisplayName("Story 6: one unbuyable item refuses everything with its Cart item and reason; nothing changes")
    void unavailableItemRefusesEverything() throws Exception {
        // given
        Listed fine = CartSupport.listed(mvc, db, images);
        Listed hidden = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, fine.variant(), 1);
        addOk(mvc, buyer, hidden.variant(), 1);
        UUID hiddenItem = CartSupport.firstItem(mvc, buyer);
        CartSupport.productAction(mvc, hidden, "hide");
        String cartBefore = CartSupport.cartJson(mvc, buyer);

        // when / then
        mvc.perform(checkout(buyer, OrderSupport.address(mvc, buyer)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_ITEMS_UNAVAILABLE"))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].cartItemId").value(hiddenItem.toString()))
                .andExpect(jsonPath("$.items[0].reason").value("PRODUCT_UNAVAILABLE"));
        assertThat(orderCount()).isZero();
        assertThat(IdentityDb.count(jdbc, "select count(*) from checkouts")).isZero();
        assertThat(IdentityDb.count(jdbc, "select count(*) from payments")).isZero();
        assertThat(CartSupport.cartJson(mvc, buyer)).isEqualTo(cartBefore);
        Tokens other = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        addOk(mvc, other, fine.variant(), 1);
        mvc.perform(getCart(other))
                .andExpect(jsonPath("$.shops[0].items[0].availableQuantity").value(3));
    }

    @Test
    @DisplayName("Story 6: each unavailable reason the Cart shows is the reason checkout reports")
    void eachReasonIsReported() throws Exception {
        refusedWith(listed -> CartSupport.productAction(mvc, listed, "hide"), "PRODUCT_UNAVAILABLE");
        refusedWith(listed -> CartSupport.deactivateShop(mvc, listed.seller()), "SHOP_UNAVAILABLE");
        refusedWith(listed -> CartSupport.setOnHand(mvc, listed, 0, 0), "OUT_OF_STOCK");
        refusedWith(listed -> CartSupport.setOnHand(mvc, listed, 0, 1), "EXCEEDS_STOCK");
    }

    private interface Change {
        void apply(Listed listed) throws Exception;
    }

    /** A fresh Buyer with 2 of a fresh Variant, broken by {@code change}, is refused with {@code reason}. */
    private void refusedWith(Change change, String reason) throws Exception {
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 2);
        change.apply(listed);
        mvc.perform(checkout(buyer, OrderSupport.address(mvc, buyer)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_ITEMS_UNAVAILABLE"))
                .andExpect(jsonPath("$.items[0].reason").value(reason));
    }

    @Test
    @DisplayName("Story 7: a Cart with nothing selected, or no items, is refused with ORDER_NO_SELECTED_ITEMS")
    void nothingSelectedIs422() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID address = OrderSupport.address(mvc, buyer);
        Tokens emptyCart = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 1);
        mvc.perform(CartSupport.selectAll(buyer, false));

        // when / then
        mvc.perform(checkout(buyer, address))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_NO_SELECTED_ITEMS"));
        mvc.perform(checkout(emptyCart, OrderSupport.address(mvc, emptyCart)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_NO_SELECTED_ITEMS"));
        assertThat(orderCount()).isZero();
    }

    @Test
    @DisplayName("Story 8: another User's Address answers the same 422 body as an unknown one")
    void otherUsersAddressAnswersLikeUnknown() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 1);
        UUID foreign = OrderSupport.address(mvc, OrderSupport.verifiedBuyer(mvc, db));

        // when
        String otherUsers = mvc.perform(checkout(buyer, foreign))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORDER_ADDRESS_NOT_FOUND"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String unknown = mvc.perform(checkout(buyer, UUID.randomUUID()))
                .andExpect(status().isUnprocessableContent())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        assertThat(otherUsers).isEqualTo(unknown);
        assertThat(orderCount()).isZero();
    }

    @Test
    @DisplayName("Story 9: a User whose email is not verified is refused with 403 IDENTITY_EMAIL_NOT_VERIFIED")
    void unverifiedEmailIs403() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        addOk(mvc, buyer, listed.variant(), 1);

        // when / then
        mvc.perform(checkout(buyer, OrderSupport.address(mvc, buyer)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("IDENTITY_EMAIL_NOT_VERIFIED"));
        assertThat(orderCount()).isZero();
    }

    @Test
    @DisplayName("A payment method other than COD is refused with 400 VALIDATION_FAILED")
    void momoIsRejectedFor400() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 1);
        UUID address = OrderSupport.address(mvc, buyer);

        // when / then
        mvc.perform(OrderSupport.checkoutWith(buyer, """
                        {"addressId":"%s","paymentMethod":"MOMO"}""".formatted(address)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("paymentMethod"));
        assertThat(orderCount()).isZero();
    }
}
