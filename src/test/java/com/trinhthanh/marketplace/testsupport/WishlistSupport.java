package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Builds the Wishlist requests of a Buyer. */
public final class WishlistSupport {

    public static final String BASE = "/api/v1/me/wishlist";

    private WishlistSupport() {}

    public static MockHttpServletRequestBuilder save(Tokens buyer, Object productId) {
        return put(BASE + "/products/" + productId).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    public static MockHttpServletRequestBuilder remove(Tokens buyer, Object productId) {
        return delete(BASE + "/products/" + productId).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    public static MockHttpServletRequestBuilder check(Tokens buyer, Object productId) {
        return get(BASE + "/products/" + productId).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    /** The Wishlist, with a raw query string such as {@code size=2}. */
    public static MockHttpServletRequestBuilder list(Tokens buyer, String query) {
        return get(BASE + (query.isEmpty() ? "" : "?" + query)).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    /** Saves and expects it to have worked. */
    public static void saveOk(MockMvc mvc, Tokens buyer, UUID productId) throws Exception {
        int status =
                mvc.perform(save(buyer, productId)).andReturn().getResponse().getStatus();
        if (status != 204) {
            throw new AssertionError("save answered " + status);
        }
    }

    public static String listJson(MockMvc mvc, Tokens buyer, String query) throws Exception {
        return mvc.perform(list(buyer, query)).andReturn().getResponse().getContentAsString();
    }
}
