package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Arranges Buyers ready to check out and builds the checkout requests, all over HTTP. */
public final class OrderSupport {

    public static final String CHECKOUTS = "/api/v1/me/checkouts";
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

    /** Checks out and returns the 201 body. */
    public static String checkoutOk(MockMvc mvc, Tokens buyer, UUID addressId) throws Exception {
        var response = mvc.perform(checkout(buyer, addressId)).andReturn().getResponse();
        if (response.getStatus() != 201) {
            throw new AssertionError(
                    "checkout answered " + response.getStatus() + ": " + response.getContentAsString());
        }
        return response.getContentAsString();
    }
}
