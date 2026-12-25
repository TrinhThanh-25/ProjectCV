package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Arranges Buyers ready to check out, checks out and reads Orders, all over HTTP. */
public final class OrderSupport {

    public static final String CHECKOUTS = "/api/v1/me/checkouts";
    public static final String ORDERS = "/api/v1/me/orders";
    public static final String SELLER_ORDERS = "/api/v1/seller/orders";
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    public static final String RECIPIENT = "Nguyen Van A";
    public static final String PHONE = "0901234567";
    public static final String LINE = "45 Le Loi, District 1, Ho Chi Minh City";

    private OrderSupport() {}

    /** A Buyer with a verified email. */
    public static Tokens verifiedBuyer(MockMvc mvc, IdentityDb db) throws Exception {
        String email = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        return buyer;
    }

    /** Saves an Address for the User and returns its ID. */
    public static UUID address(MockMvc mvc, Tokens user) throws Exception {
        String body = mvc.perform(post("/api/v1/me/addresses")
                        .header(HttpHeaders.AUTHORIZATION, user.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipientName":"%s","phone":"%s","line":"%s"}""".formatted(RECIPIENT, PHONE, LINE)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    /** A COD checkout to this Address. */
    public static MockHttpServletRequestBuilder checkout(Tokens buyer, UUID addressId) {
        return checkoutWith(buyer, codBody(addressId));
    }

    /** A checkout with this body and a fresh {@code Idempotency-Key}. */
    public static MockHttpServletRequestBuilder checkoutWith(Tokens buyer, String body) {
        return unkeyedCheckout(buyer, body)
                .header(IDEMPOTENCY_KEY, UUID.randomUUID().toString());
    }

    /** A checkout with this body and no {@code Idempotency-Key}: the test adds its own, or none. */
    public static MockHttpServletRequestBuilder unkeyedCheckout(Tokens buyer, String body) {
        return post(CHECKOUTS)
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    /** The COD checkout body for this Address. */
    public static String codBody(UUID addressId) {
        return """
                {"addressId":"%s","paymentMethod":"COD"}""".formatted(addressId);
    }

    /** The buy-now checkout body: one Variant, a quantity and the vouchers to use (null for none). */
    public static String buyNowBody(
            UUID addressId, Object variantId, int quantity, UUID shopVoucherId, UUID platformVoucherId) {
        return """
                {"addressId":"%s","paymentMethod":"COD","buyNow":{"variantId":"%s","quantity":%d,"shopVoucherId":%s,"platformVoucherId":%s}}""".formatted(addressId, variantId, quantity, quoted(shopVoucherId), quoted(platformVoucherId));
    }

    private static String quoted(UUID id) {
        return id == null ? "null" : "\"" + id + "\"";
    }

    /** A buy-now checkout without vouchers, with a fresh {@code Idempotency-Key}. */
    public static MockHttpServletRequestBuilder buyNow(Tokens buyer, UUID addressId, Object variantId, int quantity) {
        return checkoutWith(buyer, buyNowBody(addressId, variantId, quantity, null, null));
    }

    /** A buy-now checkout with these vouchers, with a fresh {@code Idempotency-Key}. */
    public static MockHttpServletRequestBuilder buyNow(
            Tokens buyer, UUID addressId, Object variantId, int quantity, UUID shopVoucherId, UUID platformVoucherId) {
        return checkoutWith(buyer, buyNowBody(addressId, variantId, quantity, shopVoucherId, platformVoucherId));
    }

    /** {@code GET /api/v1/me/checkouts/buy-now-quote} with these vouchers (null for none). */
    public static MockHttpServletRequestBuilder buyNowQuote(
            Tokens buyer, Object variantId, int quantity, UUID shopVoucherId, UUID platformVoucherId) {
        MockHttpServletRequestBuilder request = get(CHECKOUTS + "/buy-now-quote")
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .param("variantId", variantId.toString())
                .param("quantity", String.valueOf(quantity));
        if (shopVoucherId != null) {
            request.param("shopVoucherId", shopVoucherId.toString());
        }
        if (platformVoucherId != null) {
            request.param("platformVoucherId", platformVoucherId.toString());
        }
        return request;
    }

    /** Checks out and returns the 201 body. */
    public static String checkoutOk(MockMvc mvc, Tokens buyer, UUID addressId) throws Exception {
        var response = mvc.perform(checkout(buyer, addressId)).andReturn().getResponse();
        if (response.getStatus() != 201) {
            throw new AssertionError(
                    "checkout answered " + response.getStatus() + ": " + response.getContentAsString());
        }
        return response.getContentAsString();
    }

    /** Checks out the Buyer's selected items and returns the one Order's ID. */
    public static UUID placeOne(MockMvc mvc, Tokens buyer, UUID addressId) throws Exception {
        return UUID.fromString(JsonPath.read(checkoutOk(mvc, buyer, addressId), "$.orders[0].id"));
    }

    /** {@code GET /api/v1/me/orders} with this query string (may be empty). */
    public static MockHttpServletRequestBuilder listOrders(Tokens buyer, String query) {
        return get(ORDERS + (query.isEmpty() ? "" : "?" + query)).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    public static MockHttpServletRequestBuilder orderCounts(Tokens buyer) {
        return get(ORDERS + "/counts").header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    public static MockHttpServletRequestBuilder orderDetail(Tokens buyer, Object orderId) {
        return get(ORDERS + "/" + orderId).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    /** {@code GET /api/v1/seller/orders} with this query string (may be empty). */
    public static MockHttpServletRequestBuilder sellerOrders(Tokens seller, String query) {
        return get(SELLER_ORDERS + (query.isEmpty() ? "" : "?" + query))
                .header(HttpHeaders.AUTHORIZATION, seller.bearer());
    }

    public static MockHttpServletRequestBuilder sellerOrderCounts(Tokens seller) {
        return get(SELLER_ORDERS + "/counts").header(HttpHeaders.AUTHORIZATION, seller.bearer());
    }

    public static MockHttpServletRequestBuilder sellerOrderDetail(Tokens seller, Object orderId) {
        return get(SELLER_ORDERS + "/" + orderId).header(HttpHeaders.AUTHORIZATION, seller.bearer());
    }

    public static MockHttpServletRequestBuilder sellerConfirm(Tokens seller, Object orderId) {
        return post(SELLER_ORDERS + "/" + orderId + "/confirm").header(HttpHeaders.AUTHORIZATION, seller.bearer());
    }

    /** Ship with this JSON body, or with none when {@code body} is null. */
    public static MockHttpServletRequestBuilder sellerShip(Tokens seller, Object orderId, String body) {
        MockHttpServletRequestBuilder request =
                post(SELLER_ORDERS + "/" + orderId + "/ship").header(HttpHeaders.AUTHORIZATION, seller.bearer());
        return body == null
                ? request
                : request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    public static MockHttpServletRequestBuilder confirmReceipt(Tokens buyer, Object orderId) {
        return post(ORDERS + "/" + orderId + "/confirm-receipt").header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    /** Buyer cancel with this JSON body, or with none when {@code body} is null. */
    public static MockHttpServletRequestBuilder buyerCancel(Tokens buyer, Object orderId, String body) {
        return withBody(
                post(ORDERS + "/" + orderId + "/cancel").header(HttpHeaders.AUTHORIZATION, buyer.bearer()), body);
    }

    /** Seller cancel with this JSON body, or with none when {@code body} is null. */
    public static MockHttpServletRequestBuilder sellerCancel(Tokens seller, Object orderId, String body) {
        return withBody(
                post(SELLER_ORDERS + "/" + orderId + "/cancel").header(HttpHeaders.AUTHORIZATION, seller.bearer()),
                body);
    }

    private static MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder request, String body) {
        return body == null
                ? request
                : request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    /** A COD Order and the Buyer who placed it. */
    public record Placed(Tokens buyer, UUID order) {}

    public static Placed placed(MockMvc mvc, IdentityDb db, CartSupport.Listed listed, int quantity) throws Exception {
        Tokens buyer = verifiedBuyer(mvc, db);
        CartSupport.addOk(mvc, buyer, listed.variant(), quantity);
        return new Placed(buyer, placeOne(mvc, buyer, address(mvc, buyer)));
    }

    /** As {@link #placed}, confirmed and shipped by the Listed Variant's Seller. */
    public static Placed shipped(MockMvc mvc, IdentityDb db, CartSupport.Listed listed, int quantity) throws Exception {
        Placed placed = placed(mvc, db, listed, quantity);
        mvc.perform(sellerConfirm(listed.seller(), placed.order())).andReturn();
        mvc.perform(sellerShip(listed.seller(), placed.order(), null)).andReturn();
        return placed;
    }

    /** A COD Order of {@code quantity} units of the Listed Variant, placed by a new Buyer. */
    public static UUID placedOrder(MockMvc mvc, IdentityDb db, CartSupport.Listed listed, int quantity)
            throws Exception {
        Tokens buyer = verifiedBuyer(mvc, db);
        CartSupport.addOk(mvc, buyer, listed.variant(), quantity);
        return placeOne(mvc, buyer, address(mvc, buyer));
    }
}
