package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import org.springframework.http.HttpHeaders;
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
}
