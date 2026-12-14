package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Drives seller registration for tests that need a Seller. */
public final class SellerSupport {

    private SellerSupport() {}

    public static MockHttpServletRequestBuilder registrationRequest(Tokens tokens, boolean mobile) {
        return AuthSupport.client(post("/api/v1/me/seller-registration"), mobile)
                .header(HttpHeaders.AUTHORIZATION, tokens.bearer());
    }

    /** Registers a new User, verifies their email, becomes a Seller, and returns the new (mobile) tokens. */
    public static Tokens registerSeller(MockMvc mvc, IdentityDb db, String email) throws Exception {
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        return AuthSupport.tokensOf(
                mvc.perform(registrationRequest(buyer, true)).andReturn().getResponse(), true);
    }

    public static final String ADDRESS = "12 Nguyen Hue, District 1, Ho Chi Minh City";

    /** A request to create a Shop with just a name and an address line. */
    public static MockHttpServletRequestBuilder createShopRequest(Tokens seller, String name) {
        return createShopWithBody(seller, """
                {"name":"%s","addressLine":"%s"}""".formatted(name, ADDRESS));
    }

    public static MockHttpServletRequestBuilder createShopWithBody(Tokens seller, String body) {
        return post("/api/v1/seller/shop")
                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    /** Creates a Shop with this name for the Seller and returns the response status. */
    public static int createShop(MockMvc mvc, Tokens seller, String name) throws Exception {
        return mvc.perform(createShopRequest(seller, name))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    /** Registers a Seller who has a Shop. */
    public static Tokens registerSellerWithShop(MockMvc mvc, IdentityDb db, String email) throws Exception {
        Tokens seller = registerSeller(mvc, db, email);
        createShop(mvc, seller, "Shop " + email);
        return seller;
    }

    /** Creates a Product with this name in a seeded leaf Category, with no Images, and returns its ID. */
    public static UUID createProduct(MockMvc mvc, Tokens seller, String name) throws Exception {
        String body = mvc.perform(post("/api/v1/seller/products")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","categoryId":"%s"}""".formatted(name, SeededCategories.LEAF)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }
}
