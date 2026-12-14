package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The requests of an Email change, as a client sends them. */
public final class EmailChangeRequests {

    private EmailChangeRequests() {}

    public static MockHttpServletRequestBuilder start(Tokens caller, String newEmail, String currentPassword) {
        return post("/api/v1/me/email-change")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"newEmail":"%s","currentPassword":"%s"}""".formatted(newEmail, currentPassword));
    }

    public static MockHttpServletRequestBuilder prove(Tokens caller, String code) {
        return post("/api/v1/me/email-change/verify")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code":"%s"}""".formatted(code));
    }

    public static MockHttpServletRequestBuilder me(Tokens caller) {
        return get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    /** A 6-digit code that is not {@code code}. */
    public static String wrongCodeFor(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }
}
