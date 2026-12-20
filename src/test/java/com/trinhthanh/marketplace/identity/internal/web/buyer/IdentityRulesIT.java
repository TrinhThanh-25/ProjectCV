package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.prove;
import static com.trinhthanh.marketplace.testsupport.EmailChangeRequests.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.TestGoogleIdToken;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** P2 rules of admin lists, Email change and Google sign-in (ADM-27/41/43/45, EMC-05/15/33/34/48, GSI-26). */
@IntegrationTest
@AutoConfigureMockMvc
class IdentityRulesIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final RecordingMailSender mail;

    IdentityRulesIT(MockMvc mvc, JdbcTemplate jdbc, RecordingMailSender mail) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.mail = mail;
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder r, Tokens t) {
        return r.header(HttpHeaders.AUTHORIZATION, t.bearer());
    }

    private String body(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse().getContentAsString();
    }

    private static List<String> emailsIn(String json) {
        List<String> emails = JsonPath.read(json, "$.content[*].email");
        return emails;
    }

    private static String marker() {
        return "mk" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private String userWith(String marker) throws Exception {
        String email = "u-" + marker + "-" + UUID.randomUUID() + "@example.com";
        AuthSupport.register(mvc, email, true);
        return email;
    }

    @Test
    @DisplayName("ADM-27: whitespace around q is trimmed")
    void searchTermTrimmed() throws Exception {
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        String marker = marker();
        String email = userWith(marker);
        // MockMvc encodes "%20" in a URL template again (to "%2520"), so the padding is sent as a parameter value
        String found = body(auth(get("/api/v1/admin/users").param("q", "  " + marker + "  "), admin));
        assertThat(emailsIn(found)).contains(email);
    }

    @Test
    @DisplayName("ADM-41: a malformed User id on the detail is a 400, not a 500")
    void malformedUserId() throws Exception {
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        assertThat(VerifyResetSupport.status(mvc, auth(get("/api/v1/admin/users/not-a-uuid"), admin)))
                .isEqualTo(400);
    }

    @Test
    @DisplayName("ADM-43/45: a User with three roles is listed once, with no password hash or token field")
    void multiRoleUserListedOnceWithoutSecrets() throws Exception {
        Tokens admin = AuthSupport.registerAdmin(mvc, db, AuthSupport.newEmail());
        String marker = marker();
        String email = userWith(marker);
        db.grantRole(email, "SELLER");
        db.grantAdmin(email);
        String list = body(auth(get("/api/v1/admin/users?q=" + marker), admin));
        assertThat(emailsIn(list)).containsOnlyOnce(email);
        assertThat(list.toLowerCase(java.util.Locale.ROOT))
                .doesNotContain("passwordhash", "password_hash", "refreshtoken", "\"password\"");
    }

    @Test
    @DisplayName("EMC-05: the target address is trimmed and lower-cased")
    void targetNormalised() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String target = AuthSupport.newEmail();
        assertThat(VerifyResetSupport.status(
                        mvc, start(t, "  " + target.toUpperCase(java.util.Locale.ROOT) + " ", AuthSupport.PASSWORD)))
                .isEqualTo(202);
        assertThat(db.emailChangePendingAddress(email)).isEqualTo(target.toLowerCase(java.util.Locale.ROOT));
    }

    @Test
    @DisplayName(
            "EMC-15/48: a second start for the same address replaces the code: one row, the old code refused, the new one works")
    void repeatedStartLastCodeWins() throws Exception {
        String email = AuthSupport.newEmail();
        Tokens t = AuthSupport.register(mvc, email, true);
        String target = AuthSupport.newEmail();
        assertThat(VerifyResetSupport.status(mvc, start(t, target, AuthSupport.PASSWORD)))
                .isEqualTo(202);
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> mail.sentTo(target).size() == 1);
        assertThat(VerifyResetSupport.status(mvc, start(t, target, AuthSupport.PASSWORD)))
                .isEqualTo(202);
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> mail.sentTo(target).size() == 2);
        String first = mail.sentTo(target).get(0).verificationCode();
        String second = mail.sentTo(target).get(1).verificationCode();
        assertThat(db.emailChangeRows(email)).isEqualTo(1);
        if (!first.equals(second)) {
            assertThat(VerifyResetSupport.status(mvc, prove(t, first))).isBetween(400, 499);
        }
        assertThat(VerifyResetSupport.status(mvc, prove(t, second))).isEqualTo(200);
    }

    @Test
    @DisplayName("EMC-33/34: a missing or malformed code is a 400")
    void missingAndMalformedCodes() throws Exception {
        Tokens t = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        assertThat(VerifyResetSupport.status(mvc, prove(t, ""))).isEqualTo(400);
        assertThat(VerifyResetSupport.status(mvc, prove(t, "abc"))).isEqualTo(400);
    }

    @Test
    @DisplayName("GSI-26: a Google sign-in creates no Verification code and sends no mail")
    void googleUserGetsNoVerificationMail() throws Exception {
        String email = AuthSupport.newEmail();
        String idToken = TestGoogleIdToken.token().email(email).build();
        assertThat(VerifyResetSupport.status(
                        mvc,
                        AuthSupport.client(post("/api/v1/auth/google"), true)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                {"idToken":"%s"}""".formatted(idToken))))
                .isEqualTo(200);
        assertThat(db.verificationCodeHash(email)).isNull();
        Awaitility.await()
                .during(Duration.ofSeconds(1))
                .atMost(Duration.ofSeconds(5))
                .until(() -> mail.sentTo(email).isEmpty());
    }
}
