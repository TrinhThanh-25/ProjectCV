package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.OrderSupport.Placed;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Arranges completed Orders and builds the review requests of a Buyer. */
public final class ReviewSupport {

    public static final String PENDING = "/api/v1/me/pending-reviews";

    public static final String REVIEWS = "/api/v1/me/reviews";

    private ReviewSupport() {}

    /** A COD Order of one unit of each of the Listed Product's Variants, shipped by its Seller and received by the Buyer. */
    public static Placed received(MockMvc mvc, IdentityDb db, CartSupport.Listed listed) throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        return received(mvc, buyer, listed);
    }

    /** As {@link #received(MockMvc, IdentityDb, CartSupport.Listed)}, for this existing Buyer. */
    public static Placed received(MockMvc mvc, Tokens buyer, CartSupport.Listed listed) throws Exception {
        for (UUID variant : listed.variants()) {
            CartSupport.addOk(mvc, buyer, variant, 1);
        }
        Placed placed = new Placed(buyer, OrderSupport.placeOne(mvc, buyer, OrderSupport.address(mvc, buyer)));
        mvc.perform(OrderSupport.sellerConfirm(listed.seller(), placed.order())).andReturn();
        mvc.perform(OrderSupport.sellerShip(listed.seller(), placed.order(), null))
                .andReturn();
        mvc.perform(OrderSupport.confirmReceipt(buyer, placed.order())).andReturn();
        return placed;
    }

    /** {@code GET /api/v1/me/pending-reviews} with a raw query string such as {@code size=2}. */
    public static MockHttpServletRequestBuilder pending(Tokens buyer, String query) {
        return get(PENDING + (query.isEmpty() ? "" : "?" + query)).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    public static String pendingJson(MockMvc mvc, Tokens buyer, String query) throws Exception {
        return mvc.perform(pending(buyer, query)).andReturn().getResponse().getContentAsString();
    }

    /** {@code POST /api/v1/me/reviews} with a raw JSON body and a fresh {@code Idempotency-Key}. */
    public static MockHttpServletRequestBuilder createReview(Tokens buyer, String body) {
        return unkeyedCreateReview(buyer, body)
                .header(OrderSupport.IDEMPOTENCY_KEY, UUID.randomUUID().toString());
    }

    /** As {@link #createReview} with no key: the test adds its own, or none. */
    public static MockHttpServletRequestBuilder unkeyedCreateReview(Tokens buyer, String body) {
        return post(REVIEWS)
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    /** The body of a create: no comment, no images. */
    public static String reviewBody(UUID orderItemId, int rating) {
        return """
                {"orderItemId":"%s","rating":%d}""".formatted(orderItemId, rating);
    }

    /** The body of a create with a comment and images. */
    public static String reviewBody(UUID orderItemId, int rating, String comment, UUID... imageIds) {
        String ids = java.util.Arrays.stream(imageIds)
                .map(id -> "\"" + id + "\"")
                .collect(java.util.stream.Collectors.joining(","));
        return """
                {"orderItemId":"%s","rating":%d,"comment":"%s","imageIds":[%s]}""".formatted(orderItemId, rating, comment, ids);
    }
}
