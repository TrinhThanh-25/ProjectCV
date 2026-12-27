package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import jakarta.servlet.ServletException;
import java.time.Duration;
import java.util.List;
import org.awaitility.Awaitility;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Requests and mail readers shared by the Email verification and Password reset audit tests. */
public final class VerifyResetSupport {

    public static final String NEW_PASSWORD = "a brand new passphrase";

    private VerifyResetSupport() {}

    public static MockHttpServletRequestBuilder verify(Tokens caller, String code) {
        return post("/api/v1/me/email-verification")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"code":"%s"}""".formatted(code));
    }

    public static MockHttpServletRequestBuilder requestCode(Tokens caller) {
        return post("/api/v1/me/email-verification/code").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    public static String wrongCodeFor(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    /**
     * Adds an {@code Idempotency-Key} header. The label is turned into a stable UUID (the header must be one), so the
     * same label is the same key and two labels are two keys.
     */
    public static MockHttpServletRequestBuilder keyed(MockHttpServletRequestBuilder request, String label) {
        return request.header(
                "Idempotency-Key",
                java.util
                        .UUID
                        .nameUUIDFromBytes(label.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                        .toString());
    }

    public static MockHttpServletRequestBuilder from(MockHttpServletRequestBuilder request, String address) {
        return request.with(sent -> {
            sent.setRemoteAddr(address);
            return sent;
        });
    }

    public static boolean isResetMail(CapturedMail mail) {
        return mail.text() != null && mail.text().contains("/reset-password?token=");
    }

    public static boolean isVerificationMail(CapturedMail mail) {
        return mail.text() != null && !isResetMail(mail) && mail.subject().contains("Mã xác minh");
    }

    public static List<CapturedMail> verificationMails(RecordingMailSender mail, String email) {
        return mail.sentTo(email).stream()
                .filter(VerifyResetSupport::isVerificationMail)
                .toList();
    }

    public static List<CapturedMail> resetMails(RecordingMailSender mail, String email) {
        return mail.sentTo(email).stream()
                .filter(VerifyResetSupport::isResetMail)
                .toList();
    }

    /** Waits for the n-th (1-based) Verification code email to the address and returns its code. */
    public static String nthCode(RecordingMailSender mail, String email, int n) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> verificationMails(mail, email).size() >= n);
        return verificationMails(mail, email).get(n - 1).verificationCode();
    }

    /** Waits for the n-th (1-based) Reset link email to the address and returns its token. */
    public static String nthToken(RecordingMailSender mail, String email, int n) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> resetMails(mail, email).size() >= n);
        return resetMails(mail, email).get(n - 1).resetToken();
    }

    /** Asserts that no more than {@code expected} Verification code emails arrive, waiting a moment for a stray one. */
    public static void settleVerificationMails(RecordingMailSender mail, String email, int expected) {
        settle(
                () -> verificationMails(mail, email).size() == expected,
                "Verification code emails to " + "the address",
                expected);
    }

    public static void settleResetMails(RecordingMailSender mail, String email, int expected) {
        settle(() -> resetMails(mail, email).size() == expected, "Reset link emails to the address", expected);
    }

    private static void settle(java.util.function.BooleanSupplier holds, String what, int expected) {
        try {
            Awaitility.await()
                    .during(Duration.ofMillis(1500))
                    .atMost(Duration.ofSeconds(12))
                    .until(holds::getAsBoolean);
        } catch (org.awaitility.core.ConditionTimeoutException e) {
            throw new AssertionError(
                    "Expected exactly " + expected + " of the " + what + " to be sent, and no more", e);
        }
    }

    /** What a client sees: the status and the body. A replay must show the same of both. */
    public static String seen(MockHttpServletResponse response) throws Exception {
        return response.getStatus() + " " + response.getContentAsString();
    }

    /** The response, with an unhandled exception (MockMvc rethrows it) counting as a 500. */
    public static MockHttpServletResponse response(MockMvc mvc, MockHttpServletRequestBuilder request)
            throws Exception {
        try {
            return mvc.perform(request).andReturn().getResponse();
        } catch (ServletException e) {
            MockHttpServletResponse failed = new MockHttpServletResponse();
            failed.setStatus(500);
            return failed;
        }
    }

    public static int status(MockMvc mvc, MockHttpServletRequestBuilder request) throws Exception {
        return response(mvc, request).getStatus();
    }
}
