package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Drives the auth endpoints for tests that need a signed-in user. Mobile mode keeps the refresh token in the body. */
public final class AuthSupport {

    public static final String PASSWORD = "correct horse battery";
    public static final String COOKIE_NAME = "refresh_token";

    /** A sign-in's tokens. {@code refreshToken} is from the body (mobile) or the cookie (browser). */
    public record Tokens(String accessToken, String refreshToken) {

        public String bearer() {
            return "Bearer " + accessToken;
        }
    }

    private AuthSupport() {}

    public static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    public static String registerJson(String email, String password) {
        return """
                {"email":"%s","password":"%s","displayName":"Test User"}""".formatted(email, password);
    }

    public static String loginJson(String email, String password) {
        return """
                {"email":"%s","password":"%s"}""".formatted(email, password);
    }

    public static MockHttpServletRequestBuilder registerRequest(String email, String password, boolean mobile) {
        return client(post("/api/v1/auth/register"), mobile)
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerJson(email, password));
    }

    public static MockHttpServletRequestBuilder loginRequest(String email, String password, boolean mobile) {
        return client(post("/api/v1/auth/login"), mobile)
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson(email, password));
    }

    /** A refresh as a mobile client: the token is in the body. */
    public static MockHttpServletRequestBuilder mobileRefresh(String refreshToken) {
        return client(post("/api/v1/auth/refresh"), true)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"refreshToken":"%s"}""".formatted(refreshToken));
    }

    /** A refresh as a browser: the token is in the cookie, and there is no body. */
    public static MockHttpServletRequestBuilder browserRefresh(String refreshToken) {
        return post("/api/v1/auth/refresh").cookie(new Cookie(COOKIE_NAME, refreshToken));
    }

    public static MockHttpServletRequestBuilder client(MockHttpServletRequestBuilder request, boolean mobile) {
        return mobile ? request.header("X-Client-Type", "mobile") : request;
    }

    public static Tokens register(MockMvc mvc, String email, boolean mobile) throws Exception {
        return tokensOf(
                mvc.perform(registerRequest(email, PASSWORD, mobile))
                        .andReturn()
                        .getResponse(),
                mobile);
    }

    public static Tokens registerMobile(MockMvc mvc) throws Exception {
        return register(mvc, newEmail(), true);
    }

    /** Registers a new User, makes them an Admin, and signs them in again so the token carries the role. */
    public static Tokens registerAdmin(MockMvc mvc, IdentityDb db, String email) throws Exception {
        register(mvc, email, true);
        db.grantAdmin(email);
        return loginMobile(mvc, email, PASSWORD);
    }

    public static Tokens loginMobile(MockMvc mvc, String email, String password) throws Exception {
        return tokensOf(
                mvc.perform(loginRequest(email, password, true)).andReturn().getResponse(), true);
    }

    public static Tokens tokensOf(MockHttpServletResponse response, boolean mobile) throws Exception {
        String body = response.getContentAsString();
        String access = JsonPath.read(body, "$.accessToken");
        return new Tokens(access, mobile ? JsonPath.read(body, "$.refreshToken") : cookieValue(response));
    }

    /** The value in the response's {@code refresh_token} Set-Cookie header. */
    public static String cookieValue(MockHttpServletResponse response) {
        String header = setCookie(response);
        if (header == null) {
            throw new IllegalStateException("The response sets no cookie");
        }
        String prefix = COOKIE_NAME + "=";
        return header.substring(prefix.length(), header.indexOf(';'));
    }

    public static @Nullable String setCookie(MockHttpServletResponse response) {
        return response.getHeader(HttpHeaders.SET_COOKIE);
    }

    /** Asks for a Reset link. */
    public static MockHttpServletRequestBuilder resetRequest(String email) {
        return post("/api/v1/auth/password-reset/request")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s"}""".formatted(email));
    }

    /** Submits a Reset link's token with the new password. */
    public static MockHttpServletRequestBuilder resetSubmit(String token, String newPassword) {
        return post("/api/v1/auth/password-reset")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"token":"%s","newPassword":"%s"}""".formatted(token, newPassword));
    }
}
