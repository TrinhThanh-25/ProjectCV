package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Builds the voucher requests of an Admin, and creates vouchers over HTTP. */
public final class VoucherSupport {

    public static final String PLATFORM = "/api/v1/admin/platform-vouchers";

    private VoucherSupport() {}

    /** A code no other test has used. */
    public static String newCode() {
        return "V"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase(Locale.ROOT);
    }

    /** A valid create body for a window around {@code now}; callers swap one field to make it invalid. */
    public static String body(String kind, String code, Instant validFrom, Instant validUntil) {
        return """
                {"kind":"%s","code":"%s","title":"Welcome","discountType":"PERCENTAGE","value":10,
                 "minSpend":{"amount":"100000","currency":"VND"},"maxDiscount":{"amount":"50000","currency":"VND"},
                 "usageLimit":100,"validFrom":"%s","validUntil":"%s"}""".formatted(kind, code, validFrom, validUntil);
    }

    /** The edit body: every term of {@link #body} except the kind and the code. */
    public static String editBody(String title, int value, Instant validFrom, Instant validUntil) {
        return """
                {"title":"%s","discountType":"PERCENTAGE","value":%d,
                 "minSpend":{"amount":"200000","currency":"VND"},"maxDiscount":null,
                 "usageLimit":100,"validFrom":"%s","validUntil":"%s"}""".formatted(title, value, validFrom, validUntil);
    }

    public static MockHttpServletRequestBuilder create(Tokens admin, String body) {
        return post(PLATFORM)
                .header(HttpHeaders.AUTHORIZATION, admin.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    public static MockHttpServletRequestBuilder edit(Tokens admin, Object id, String body) {
        return put(PLATFORM + "/" + id)
                .header(HttpHeaders.AUTHORIZATION, admin.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    public static MockHttpServletRequestBuilder deactivate(Tokens admin, Object id) {
        return post(PLATFORM + "/" + id + "/deactivate").header(HttpHeaders.AUTHORIZATION, admin.bearer());
    }

    public static MockHttpServletRequestBuilder read(Tokens admin, String pathAndQuery) {
        return get(PLATFORM + pathAndQuery).header(HttpHeaders.AUTHORIZATION, admin.bearer());
    }

    /** Creates an active, global Platform voucher and returns its ID. */
    public static UUID createGlobal(MockMvc mvc, Tokens admin, Instant now) throws Exception {
        String json = mvc.perform(create(
                        admin, body("GLOBAL", newCode(), now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(30)))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(json, "$.id"));
    }
}
