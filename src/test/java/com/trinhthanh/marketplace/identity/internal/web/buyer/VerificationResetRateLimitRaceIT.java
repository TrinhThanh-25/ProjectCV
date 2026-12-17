package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.NEW_PASSWORD;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.nthToken;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.requestCode;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.settleResetMails;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.settleVerificationMails;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.status;
import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.verify;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.VerifyResetDb;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Audit tests (verification-reset audit): the Verification and Reset limits under concurrent requests, with the real
 * Bucket4j limiter (single instance) and the quotas lowered to 3. A limited request must be refused before it replaces
 * a code, stores a token, consumes a token or changes a credential. Each test uses its own client addresses and
 * emails, because buckets live as long as the application context. Covers VRT-03..05, 08..13. Registration/resend
 * sharing (VRT-01/02) and the sequential limits (VRT-06/07/14) are {@code VerificationSendRateLimitIT},
 * {@code VerificationSendMinuteLimitIT} and {@code PasswordResetRateLimitIT}. Same-key replay against an exhausted
 * quota (VRT-16..18) is POLICY_DECISION_REQUIRED.
 */
@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(
        properties = {
            "marketplace.rate-limit.limits.verification-send-ip.requests=3",
            "marketplace.rate-limit.limits.verification-send-user-hour.requests=3",
            "marketplace.rate-limit.limits.password-reset-account.requests=3",
            "marketplace.rate-limit.limits.password-reset-submit-ip.requests=3"
        })
class VerificationResetRateLimitRaceIT {

    private final MockMvc mvc;
    private final RecordingMailSender mail;
    private final IdentityDb db;
    private final VerifyResetDb rows;

    VerificationResetRateLimitRaceIT(MockMvc mvc, RecordingMailSender mail, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.mail = mail;
        this.db = new IdentityDb(jdbc);
        this.rows = new VerifyResetDb(jdbc);
    }

    private record Account(String email, Tokens tokens, String firstCode) {}

    /** Registers from its own address, so the code sent at register counts against that address only. */
    private Account accountFrom(String address) throws Exception {
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.tokensOf(
                mvc.perform(from(AuthSupport.registerRequest(email, AuthSupport.PASSWORD, true), address))
                        .andReturn()
                        .getResponse(),
                true);
        return new Account(email, tokens, nthCode(mail, email, 1));
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder from(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String address) {
        return VerifyResetSupport.from(request, address);
    }

    private static long count(List<Integer> statuses, int status) {
        return statuses.stream().filter(s -> s == status).count();
    }

    @Test
    @DisplayName(
            "VRT-03/08/09: concurrent resends of different Users from one address: exactly the quota succeed, the rest change nothing")
    void resendsSharingAnAddress() throws Exception {
        // given six Users (each registered from its own address) and one shared address with a quota of 3
        List<Account> accounts = new ArrayList<>();
        List<String> hashes = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Account a = accountFrom("198.51.100." + (10 + i));
            accounts.add(a);
            hashes.add(db.verificationCodeHash(a.email()));
        }
        List<Callable<Integer>> resends = accounts.stream()
                .<Callable<Integer>>map(a -> () -> status(mvc, from(requestCode(a.tokens()), "198.51.100.200")))
                .toList();

        // when they all resend at the same moment
        List<Integer> statuses = RaceSupport.raceAll(resends);

        // then three were accepted and three were limited
        assertThat(count(statuses, 202)).isEqualTo(3);
        assertThat(count(statuses, 429)).isEqualTo(3);
        // and a limited resend replaced no code and published no email, while an accepted one did
        for (int i = 0; i < 6; i++) {
            Account a = accounts.get(i);
            if (statuses.get(i) == 429) {
                assertThat(db.verificationCodeHash(a.email())).isEqualTo(hashes.get(i));
                settleVerificationMails(mail, a.email(), 1);
            } else {
                assertThat(db.verificationCodeHash(a.email())).isNotEqualTo(hashes.get(i));
                assertThat(status(mvc, verify(a.tokens(), nthCode(mail, a.email(), 2))))
                        .isEqualTo(204);
            }
        }
    }

    @Test
    @DisplayName("VRT-04: concurrent resends of one User from several addresses: exactly the hourly quota succeeds")
    void resendsOfOneUserAcrossSessions() throws Exception {
        // given a User who used 1 of 3 hourly sends at register
        Account a = accountFrom("198.51.100.50");
        List<Callable<Integer>> resends = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String address = "198.51.100." + (60 + i);
            resends.add(() -> status(mvc, from(requestCode(a.tokens()), address)));
        }

        // when
        List<Integer> statuses = RaceSupport.raceAll(resends);

        // then two more were sent, the others refused, and the single code row is intact
        assertThat(count(statuses, 202)).isEqualTo(2);
        assertThat(count(statuses, 429)).isEqualTo(4);
        settleVerificationMails(mail, a.email(), 3);
        assertThat(rows.codeRows(a.email())).isEqualTo(1);
        assertThat(db.verificationAttempts(a.email())).isZero();
    }

    @Test
    @DisplayName(
            "VRT-05: asking for a code when the email is already verified is 409 every time and never rate limited")
    void alreadyVerifiedResendCostsNoAllowance() throws Exception {
        // given a verified User and a quota of 3
        Account a = accountFrom("198.51.100.80");
        assertThat(status(mvc, verify(a.tokens(), a.firstCode()))).isEqualTo(204);

        // when they ask five times
        List<Integer> statuses = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            statuses.add(status(mvc, from(requestCode(a.tokens()), "198.51.100.81")));
        }

        // then
        assertThat(statuses).containsOnly(409);
    }

    @Test
    @DisplayName("VRT-09/10: concurrent Reset requests for one email in different spellings share one quota")
    void resetRequestsUnderTheEmailQuota() throws Exception {
        // given a registered email and a quota of 3 per normalised email
        Account a = accountFrom("198.51.100.90");
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String spelled = i % 2 == 0 ? a.email() : a.email().toUpperCase(Locale.ROOT);
            String address = "198.51.100." + (100 + i);
            requests.add(() -> status(mvc, from(AuthSupport.resetRequest(spelled), address)));
        }

        // when
        List<Integer> statuses = RaceSupport.raceAll(requests);

        // then three were accepted (and emailed), three limited, and one token is stored
        assertThat(count(statuses, 202)).isEqualTo(3);
        assertThat(count(statuses, 429)).isEqualTo(3);
        settleResetMails(mail, a.email(), 3);
        assertThat(rows.resetRows(a.email())).isEqualTo(1);
    }

    @Test
    @DisplayName("VRT-12: a Reset request refused by the quota replaces no token and sends no email")
    void limitedResetRequestReplacesNothing() throws Exception {
        // given the quota of 3 is used up
        Account a = accountFrom("198.51.100.120");
        for (int i = 0; i < 3; i++) {
            assertThat(status(mvc, from(AuthSupport.resetRequest(a.email()), "198.51.100.121")))
                    .isEqualTo(202);
        }
        String latest = nthToken(mail, a.email(), 3);
        String hash = db.resetTokenHash(a.email());

        // when a fourth request arrives
        int limited = status(mvc, from(AuthSupport.resetRequest(a.email()), "198.51.100.122"));

        // then it is refused, the third token is still the stored one and still works
        assertThat(limited).isEqualTo(429);
        assertThat(db.resetTokenHash(a.email())).isEqualTo(hash);
        settleResetMails(mail, a.email(), 3);
        assertThat(status(mvc, AuthSupport.resetSubmit(latest, NEW_PASSWORD))).isEqualTo(204);
    }

    @Test
    @DisplayName(
            "VRT-11/13: concurrent Reset submits from one address: exactly the quota succeed, a limited one consumes nothing")
    void resetSubmitsUnderTheAddressQuota() throws Exception {
        // given six Users with a Reset link each, and one address with a quota of 3 submits
        List<Account> accounts = new ArrayList<>();
        List<String> tokens = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Account a = accountFrom("198.51.100." + (130 + i));
            assertThat(status(mvc, from(AuthSupport.resetRequest(a.email()), "198.51.100." + (140 + i))))
                    .isEqualTo(202);
            accounts.add(a);
            tokens.add(nthToken(mail, a.email(), 1));
        }
        List<Callable<Integer>> submits = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String token = tokens.get(i);
            submits.add(() -> status(mvc, from(AuthSupport.resetSubmit(token, NEW_PASSWORD), "198.51.100.200")));
        }

        // when they all submit at the same moment
        List<Integer> statuses = RaceSupport.raceAll(submits);

        // then three reset their password, and the three limited ones changed nothing and kept their token
        assertThat(count(statuses, 204)).isEqualTo(3);
        assertThat(count(statuses, 429)).isEqualTo(3);
        for (int i = 0; i < 6; i++) {
            Account a = accounts.get(i);
            if (statuses.get(i) == 204) {
                assertThat(status(mvc, AuthSupport.loginRequest(a.email(), NEW_PASSWORD, true)))
                        .isEqualTo(200);
            } else {
                assertThat(rows.resetRows(a.email())).isEqualTo(1);
                assertThat(status(mvc, AuthSupport.loginRequest(a.email(), AuthSupport.PASSWORD, true)))
                        .isEqualTo(200);
            }
        }
    }
}
