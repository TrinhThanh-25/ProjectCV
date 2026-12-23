package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Builds the Follow requests of a Buyer. */
public final class FollowSupport {

    public static final String BASE = "/api/v1/me/followed-shops";

    private FollowSupport() {}

    public static MockHttpServletRequestBuilder follow(Tokens buyer, Object shopId) {
        return put(BASE + "/" + shopId).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    public static MockHttpServletRequestBuilder unfollow(Tokens buyer, Object shopId) {
        return delete(BASE + "/" + shopId).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    public static MockHttpServletRequestBuilder check(Tokens buyer, Object shopId) {
        return get(BASE + "/" + shopId).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    /** The followed Shops, with a raw query string such as {@code size=2}. */
    public static MockHttpServletRequestBuilder list(Tokens buyer, String query) {
        return get(BASE + (query.isEmpty() ? "" : "?" + query)).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    /** Follows and expects it to have worked. */
    public static void followOk(MockMvc mvc, Tokens buyer, UUID shopId) throws Exception {
        int status =
                mvc.perform(follow(buyer, shopId)).andReturn().getResponse().getStatus();
        if (status != 204) {
            throw new AssertionError("follow answered " + status);
        }
    }

    public static String listJson(MockMvc mvc, Tokens buyer, String query) throws Exception {
        return mvc.perform(list(buyer, query)).andReturn().getResponse().getContentAsString();
    }

    /** The ID of the Seller's Shop. */
    public static UUID shopId(MockMvc mvc, Tokens seller) throws Exception {
        String body = mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    public static void reactivateShop(MockMvc mvc, Tokens seller) throws Exception {
        mvc.perform(post("/api/v1/seller/shop/reactivate").header(HttpHeaders.AUTHORIZATION, seller.bearer()));
    }
}
