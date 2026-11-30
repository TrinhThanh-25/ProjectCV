package com.trinhthanh.marketplace.platform.internal.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.platform.AccessTokenApi;
import com.trinhthanh.marketplace.platform.IssuedAccessToken;
import com.trinhthanh.marketplace.shared.id.SessionId;
import com.trinhthanh.marketplace.shared.id.UserId;
import com.trinhthanh.marketplace.shared.security.Role;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.ProbeController;
import com.trinhthanh.marketplace.testsupport.TestInfrastructure;
import com.trinhthanh.marketplace.testsupport.TestJwt;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The request pipeline as a client sees it: authentication, role rules, deny by default, headers, CORS and limits. */
@IntegrationTest
@AutoConfigureMockMvc
@Import(ProbeController.class)
class SecurityFilterChainIT {

    private static final String PROBLEM_JSON = "application/problem+json";
    private static final String FRONTEND = "http://localhost:3000";

    private final MockMvc mvc;
    private final AccessTokenApi accessTokens;

    SecurityFilterChainIT(MockMvc mvc, AccessTokenApi accessTokens) {
        this.mvc = mvc;
        this.accessTokens = accessTokens;
    }

    private static MockHttpServletRequestBuilder asCaller(MockHttpServletRequestBuilder request, String... roles) {
        return request.header(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + TestJwt.token().roles(roles).build());
    }

    private static ResultActions expectProblem(ResultActions result, int status, String code) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code));
    }

    @Test
    @DisplayName("A request with no token is 401 AUTHENTICATION_REQUIRED, with a Bearer challenge")
    void noToken() throws Exception {
        // when
        ResultActions result = mvc.perform(get("/api/v1/me/whoami"));

        // then
        expectProblem(result, 401, "AUTHENTICATION_REQUIRED")
                .andExpect(jsonPath("$.instance").value("/api/v1/me/whoami"))
                .andExpect(mvcResult -> assertThat(mvcResult.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE))
                        .startsWith("Bearer"));
    }

    @Test
    @DisplayName("A garbage token, an unknown kid, a forged signature and an expired token are all 401")
    void invalidTokens() throws Exception {
        // given
        List<String> tokens = List.of(
                "garbage",
                TestJwt.token().kid(TestJwt.UNCONFIGURED_KID).build(),
                TestJwt.token().kid(TestJwt.KID).signedBy(TestJwt.ROTATED_KID).build(),
                TestJwt.token().withoutKid().build(),
                TestJwt.token()
                        .issuedAt(TestInfrastructure.NOW.minus(Duration.ofHours(1)))
                        .expiresAt(TestInfrastructure.NOW.minus(Duration.ofMinutes(5)))
                        .build());

        // when / then
        for (String token : tokens) {
            expectProblem(
                    mvc.perform(get("/api/v1/me/whoami").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)),
                    401,
                    "AUTHENTICATION_REQUIRED");
        }
    }

    @Test
    @DisplayName("A token whose subject is not a user ID, or whose role is unknown, is 401")
    void malformedClaims() throws Exception {
        // when / then
        expectProblem(
                mvc.perform(get("/api/v1/me/whoami")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + TestJwt.token().subject("alice").build())),
                401,
                "AUTHENTICATION_REQUIRED");
        expectProblem(
                mvc.perform(get("/api/v1/me/whoami")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + TestJwt.token().roles("EMPEROR").build())),
                401,
                "AUTHENTICATION_REQUIRED");
    }

    @Test
    @DisplayName("A token signed by either configured key is accepted, so keys can rotate")
    void rotation() throws Exception {
        // when / then
        for (String kid : List.of(TestJwt.KID, TestJwt.ROTATED_KID)) {
            mvc.perform(get("/api/v1/me/whoami")
                            .header(
                                    HttpHeaders.AUTHORIZATION,
                                    "Bearer " + TestJwt.token().kid(kid).build()))
                    .andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("A token minted by AccessTokenApi is accepted, and CurrentUser reads its user, roles and session")
    void issuedTokenIsAccepted() throws Exception {
        // given
        UserId user = new UserId(UUID.randomUUID());
        SessionId session = new SessionId(UUID.randomUUID());
        IssuedAccessToken token = accessTokens.issue(user, Set.of(Role.BUYER), session);

        // when / then
        mvc.perform(get("/api/v1/me/whoami").header(HttpHeaders.AUTHORIZATION, "Bearer " + token.value()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.value().toString()))
                .andExpect(jsonPath("$.roles[0]").value("BUYER"))
                .andExpect(jsonPath("$.sessionId").value(session.value().toString()));
    }

    @Test
    @DisplayName("CurrentUser exposes the caller's ID and roles from the token")
    void currentUser() throws Exception {
        // given
        UUID id = UUID.randomUUID();
        String token =
                TestJwt.token().subject(id.toString()).roles("BUYER", "SELLER").build();

        // when / then
        mvc.perform(get("/api/v1/me/whoami").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.roles[0]").value("BUYER"))
                .andExpect(jsonPath("$.roles[1]").value("SELLER"));
    }

    @Test
    @DisplayName("URL rules: admin needs ADMIN, seller needs SELLER, and a wrong role is 403 ACCESS_DENIED")
    void roleRules() throws Exception {
        // when / then
        expectProblem(mvc.perform(asCaller(get("/api/v1/admin/ping"), "BUYER", "SELLER")), 403, "ACCESS_DENIED");
        expectProblem(mvc.perform(asCaller(get("/api/v1/seller/ping"), "BUYER")), 403, "ACCESS_DENIED");
        mvc.perform(asCaller(get("/api/v1/admin/ping"), "ADMIN")).andExpect(status().isOk());
        mvc.perform(asCaller(get("/api/v1/seller/ping"), "SELLER")).andExpect(status().isOk());
        expectProblem(mvc.perform(get("/api/v1/admin/ping")), 401, "AUTHENTICATION_REQUIRED");
    }

    @Test
    @DisplayName("Anything no rule matches is denied: 401 for an anonymous caller, 403 for an authenticated one")
    void denyByDefault() throws Exception {
        // when / then
        expectProblem(mvc.perform(get("/api/v1/products")), 401, "AUTHENTICATION_REQUIRED");
        expectProblem(mvc.perform(get("/")), 401, "AUTHENTICATION_REQUIRED");
        expectProblem(mvc.perform(asCaller(get("/api/v1/products"), "ADMIN")), 403, "ACCESS_DENIED");
        expectProblem(mvc.perform(asCaller(get("/internal/anything"), "ADMIN")), 403, "ACCESS_DENIED");
    }

    @Test
    @DisplayName("A role check by @PreAuthorize is 403 ACCESS_DENIED through the same Problem Details")
    void methodSecurity() throws Exception {
        // when / then
        expectProblem(mvc.perform(asCaller(get("/api/v1/me/method-secured"), "BUYER")), 403, "ACCESS_DENIED");
        mvc.perform(asCaller(get("/api/v1/me/method-secured"), "ADMIN")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Framework and unexpected errors behind the chain are Problem Details with a code")
    void errorsBehindTheChain() throws Exception {
        // when / then
        expectProblem(mvc.perform(asCaller(get("/api/v1/me/no-such-route"))), 404, "NOT_FOUND");
        expectProblem(mvc.perform(asCaller(get("/api/v1/me/boom"))), 500, "INTERNAL_ERROR");
        expectProblem(mvc.perform(asCaller(get("/api/v1/me/stale"))), 409, "CONCURRENT_MODIFICATION");
        expectProblem(mvc.perform(asCaller(get("/api/v1/me/missing"))), 404, "PROBE_NOT_FOUND");
        expectProblem(
                mvc.perform(asCaller(post("/api/v1/me/named"))
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("hi")),
                415,
                "UNSUPPORTED_MEDIA_TYPE");
        expectProblem(
                mvc.perform(asCaller(get("/api/v1/me/only-json")).accept(MediaType.APPLICATION_XML)),
                406,
                "NOT_ACCEPTABLE");
    }

    @Test
    @DisplayName("Paging parameters are validated on the real MVC stack")
    void pagingParameters() throws Exception {
        // when / then
        mvc.perform(asCaller(get("/api/v1/me/offset-page")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(20));
        expectProblem(
                        mvc.perform(asCaller(get("/api/v1/me/offset-page").param("size", "101"))),
                        400,
                        "VALIDATION_FAILED")
                .andExpect(jsonPath("$.errors[0].field").value("size"));
    }

    @Test
    @DisplayName("Responses carry the security headers")
    void securityHeaders() throws Exception {
        // when / then
        mvc.perform(asCaller(get("/api/v1/me/whoami"), "BUYER"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
                .andExpect(header().string("Strict-Transport-Security", "max-age=31536000 ; includeSubDomains"))
                .andExpect(mvcResult -> assertThat(mvcResult.getResponse().getHeader("Cache-Control"))
                        .contains("no-store"));
        mvc.perform(get("/api/v1/me/whoami")).andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    @DisplayName("CORS: a preflight from the configured origin is allowed, and from any other origin is refused")
    void cors() throws Exception {
        // when / then
        mvc.perform(options("/api/v1/me/named")
                        .header(HttpHeaders.ORIGIN, FRONTEND)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(
                                HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                                "authorization,content-type,idempotency-key"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "3600"));
        mvc.perform(options("/api/v1/me/named")
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        mvc.perform(asCaller(get("/api/v1/me/whoami"), "BUYER").header(HttpHeaders.ORIGIN, FRONTEND))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND));
        // an error response is readable by the allowed frontend too
        mvc.perform(get("/api/v1/me/whoami").header(HttpHeaders.ORIGIN, FRONTEND))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND));
    }

    @Test
    @DisplayName("A body over the request size limit is 413 PAYLOAD_TOO_LARGE before it is read")
    void requestSizeLimit() throws Exception {
        // given
        byte[] tooLarge = new byte[1024 * 1024 + 1];

        // when
        ResultActions result = mvc.perform(asCaller(post("/api/v1/me/named"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(tooLarge));

        // then
        expectProblem(result, 413, "PAYLOAD_TOO_LARGE");
    }

    @Test
    @DisplayName("Money is read and written in the contract form by the application's mapper")
    void moneyContract() throws Exception {
        // when / then
        mvc.perform(asCaller(post("/api/v1/me/prices"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":{\"amount\":\"125000\",\"currency\":\"VND\"}}"))
                .andExpect(status().isOk())
                .andExpect(content()
                        .json("{\"price\":{\"amount\":\"125000\",\"currency\":\"VND\"}}", JsonCompareMode.STRICT));
        expectProblem(
                mvc.perform(asCaller(post("/api/v1/me/prices"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":{\"amount\":125000,\"currency\":\"VND\"}}")),
                400,
                "MALFORMED_REQUEST");
    }

    @Test
    @DisplayName("Token times are judged by the application clock: a token not valid yet is 401")
    void applicationClockJudgesTokenTimes() throws Exception {
        // given
        String notYetValid = TestJwt.token()
                .notBefore(TestInfrastructure.NOW.plus(Duration.ofMinutes(5)))
                .build();
        String noExpiry = TestJwt.token().withoutExpiry().build();

        // when / then
        for (String token : List.of(notYetValid, noExpiry)) {
            expectProblem(
                    mvc.perform(get("/api/v1/me/whoami").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)),
                    401,
                    "AUTHENTICATION_REQUIRED");
        }
    }
}
