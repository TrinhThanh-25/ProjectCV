package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Starting an Email change counts toward the Verification code send limits, the same buckets. The register code uses
 * the first of the 2 per minute and 2 per address; each test uses its own client addresses, and a test that wants the
 * per-User limit to be the one that trips never repeats an address.
 */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(
        properties = {
            "marketplace.rate-limit.limits.verification-send-user-minute.requests=2",
            "marketplace.rate-limit.limits.verification-send-ip.requests=2"
        })
class EmailChangeRateLimitIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;

    EmailChangeRateLimitIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
    }

    private static MockHttpServletRequestBuilder fromAddress(MockHttpServletRequestBuilder request, String address) {
        return request.with(sent -> {
            sent.setRemoteAddr(address);
            return sent;
        });
    }

    private Tokens registerFrom(String email, String address) throws Exception {
        return AuthSupport.tokensOf(
                mvc.perform(fromAddress(AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true), address))
                        .andReturn()
                        .getResponse(),
                true);
    }

    private static MockHttpServletRequestBuilder startFrom(Tokens caller, String newEmail, String address) {
        return fromAddress(start(caller, newEmail, AuthSupport.PASSWORD), address);
    }

    private static MockHttpServletRequestBuilder requestCodeFrom(Tokens caller, String address) {
        return fromAddress(
                post("/api/v1/me/email-verification/code").header(HttpHeaders.AUTHORIZATION, caller.bearer()), address);
    }

    @Test
    @DisplayName("A second start within a minute is 429 RATE_LIMITED with Retry-After, and stores and sends nothing")
    void secondStartWithinAMinuteIsLimited() throws Exception {
        // given register used 1 of the 2 per minute, and the first start the other
        String email = AuthSupport.newEmail();
        String first = AuthSupport.newEmail();
        String second = AuthSupport.newEmail();
        Tokens caller = registerFrom(email, "203.0.113.40");
        mvc.perform(startFrom(caller, first, "203.0.113.41")).andExpect(status().isAccepted());
        mail.awaitTo(first);

        // when / then
        mvc.perform(startFrom(caller, second, "203.0.113.42"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
        assertThat(db.emailChangePendingAddress(email)).isEqualTo(first);
        assertThat(mail.sentTo(second)).isEmpty();
    }

    @Test
    @DisplayName(
            "The buckets are shared with Email verification: a code request after a start is 429, and so is the reverse")
    void limitsAreSharedBothWays() throws Exception {
        // given a User who started an Email change: register and start used both of the 2 per minute
        Tokens startedFirst = registerFrom(AuthSupport.newEmail(), "203.0.113.50");
        mvc.perform(startFrom(startedFirst, AuthSupport.newEmail(), "203.0.113.51"))
                .andExpect(status().isAccepted());

        // and one who asked for a Verification code
        String other = AuthSupport.newEmail();
        Tokens askedFirst = registerFrom(other, "203.0.113.52");
        mvc.perform(requestCodeFrom(askedFirst, "203.0.113.53")).andExpect(status().isAccepted());

        // when / then
        mvc.perform(requestCodeFrom(startedFirst, "203.0.113.54"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
        String refused = AuthSupport.newEmail();
        mvc.perform(startFrom(askedFirst, refused, "203.0.113.55"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
        assertThat(db.emailChangeRows(other)).isZero();
        assertThat(mail.sentTo(refused)).isEmpty();
    }

    @Test
    @DisplayName("Starts are limited per client IP across Users")
    void ipLimitAcrossUsers() throws Exception {
        // given three Users, each registered from their own address, starting from one shared address
        String shared = "203.0.113.60";
        Tokens first = registerFrom(AuthSupport.newEmail(), "203.0.113.61");
        Tokens second = registerFrom(AuthSupport.newEmail(), "203.0.113.62");
        Tokens third = registerFrom(AuthSupport.newEmail(), "203.0.113.63");

        // when / then
        mvc.perform(startFrom(first, AuthSupport.newEmail(), shared)).andExpect(status().isAccepted());
        mvc.perform(startFrom(second, AuthSupport.newEmail(), shared)).andExpect(status().isAccepted());
        mvc.perform(startFrom(third, AuthSupport.newEmail(), shared))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
    }
}
