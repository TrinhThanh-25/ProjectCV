package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * The auth rate limits (issue 06). The sizes below are set by configuration, which is itself what is tested: the limit
 * of each test is not the production value but the one this class configures. Each test uses its own client addresses,
 * because the buckets live as long as the application context.
 */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(
        properties = {
            "marketplace.rate-limit.limits.login-ip.requests=2",
            "marketplace.rate-limit.limits.login-account.requests=3",
            "marketplace.rate-limit.limits.register-ip.requests=2",
            "marketplace.rate-limit.limits.refresh-ip.requests=2",
            "marketplace.rate-limit.limits.refresh-session.requests=2"
        })
class AuthRateLimitIT {

    private static final AtomicInteger NEXT_ADDRESS = new AtomicInteger(1);

    private final MockMvc mvc;

    AuthRateLimitIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    private static String newAddress() {
        int n = NEXT_ADDRESS.getAndIncrement();
        return "198.51.%d.%d".formatted(n / 250, n % 250 + 1);
    }

    private static RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request, String address) throws Exception {
        return mvc.perform(request.with(from(address))).andReturn().getResponse();
    }

    private void expectRateLimited(MockHttpServletRequestBuilder request, String address) throws Exception {
        mvc.perform(request.with(from(address)))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("Login is limited per client IP: the third attempt in the window is 429 RATE_LIMITED with Retry-After")
    void loginPerIp() throws Exception {
        // given
        String address = newAddress();
        String email = AuthSupport.newEmail();

        // when two attempts use the allowance
        assertThat(send(AuthSupport.loginRequest(email, "wrong password", true), address)
                        .getStatus())
                .isEqualTo(401);
        assertThat(send(AuthSupport.loginRequest(email, "wrong password", true), address)
                        .getStatus())
                .isEqualTo(401);

        // then the third is refused, and another address is not affected
        expectRateLimited(AuthSupport.loginRequest(email, "wrong password", true), address);
        assertThat(send(AuthSupport.loginRequest(email, "wrong password", true), newAddress())
                        .getStatus())
                .isEqualTo(401);
    }

    @Test
    @DisplayName("Login is limited per account: one email tried from several addresses is stopped on the fourth try")
    void loginPerAccount() throws Exception {
        // given
        String email = AuthSupport.newEmail();

        // when
        for (int i = 0; i < 3; i++) {
            assertThat(send(AuthSupport.loginRequest(email, "wrong password", true), newAddress())
                            .getStatus())
                    .isEqualTo(401);
        }

        // then
        expectRateLimited(AuthSupport.loginRequest(email, "wrong password", true), newAddress());
    }

    @Test
    @DisplayName("Register is limited per client IP")
    void registerPerIp() throws Exception {
        // given
        String address = newAddress();

        // when
        for (int i = 0; i < 2; i++) {
            assertThat(send(AuthSupport.registerRequest(AuthSupport.newEmail(), AuthSupport.PASSWORD, true), address)
                            .getStatus())
                    .isEqualTo(201);
        }

        // then
        expectRateLimited(AuthSupport.registerRequest(AuthSupport.newEmail(), AuthSupport.PASSWORD, true), address);
    }

    @Test
    @DisplayName("Refresh is limited per client IP")
    void refreshPerIp() throws Exception {
        // given
        String address = newAddress();

        // when
        for (int i = 0; i < 2; i++) {
            assertThat(send(AuthSupport.mobileRefresh("unknown"), address).getStatus())
                    .isEqualTo(401);
        }

        // then
        expectRateLimited(AuthSupport.mobileRefresh("unknown"), address);
    }

    @Test
    @DisplayName("Refresh is limited per Session: a third refresh of one Session is 429, whatever the address")
    void refreshPerSession() throws Exception {
        // given
        Tokens tokens = AuthSupport.register(mvc, AuthSupport.newEmail(), true);

        // when two refreshes from different addresses
        Tokens second =
                AuthSupport.tokensOf(send(AuthSupport.mobileRefresh(tokens.refreshToken()), newAddress()), true);
        Tokens third = AuthSupport.tokensOf(send(AuthSupport.mobileRefresh(second.refreshToken()), newAddress()), true);

        // then the Session has used its allowance
        expectRateLimited(AuthSupport.mobileRefresh(third.refreshToken()), newAddress());
    }
}
