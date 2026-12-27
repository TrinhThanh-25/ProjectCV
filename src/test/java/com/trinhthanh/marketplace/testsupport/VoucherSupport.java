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

    public static final String SHOP = "/api/v1/seller/vouchers";

    /** A valid Seller create body: {@link #body} without the kind. */
    public static String shopBody(String code, Instant validFrom, Instant validUntil) {
        return body("GLOBAL", code, validFrom, validUntil).replace("\"kind\":\"GLOBAL\",", "");
    }

    public static MockHttpServletRequestBuilder shopCreate(Tokens seller, String body) {
        return post(SHOP)
                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    public static MockHttpServletRequestBuilder shopEdit(Tokens seller, Object id, String body) {
        return put(SHOP + "/" + id)
                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    public static MockHttpServletRequestBuilder shopDeactivate(Tokens seller, Object id) {
        return post(SHOP + "/" + id + "/deactivate").header(HttpHeaders.AUTHORIZATION, seller.bearer());
    }

    public static MockHttpServletRequestBuilder shopRead(Tokens seller, String pathAndQuery) {
        return get(SHOP + pathAndQuery).header(HttpHeaders.AUTHORIZATION, seller.bearer());
    }

    /** Creates a Shop voucher active around {@code now} and returns its ID. */
    public static UUID createShopVoucher(MockMvc mvc, Tokens seller, Instant now) throws Exception {
        String json = mvc.perform(shopCreate(
                        seller, shopBody(newCode(), now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(30)))))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(json, "$.id"));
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

    public static final String WALLET = "/api/v1/me/voucher-wallet";

    public static MockHttpServletRequestBuilder wallet(Tokens buyer) {
        return get(WALLET).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    public static MockHttpServletRequestBuilder claim(Tokens buyer, String code) {
        return post(WALLET + "/claims")
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"" + code + "\"}");
    }

    /** {@code body} with this minimum spend in place of the default 100000. */
    public static String withMinSpend(String body, String minSpend) {
        return body.replace("\"minSpend\":{\"amount\":\"100000\"", "\"minSpend\":{\"amount\":\"" + minSpend + "\"");
    }

    /** {@code body} with a fixed amount discount of this value in place of 10 percent. */
    public static String withFixed(String body, int value) {
        return body.replace(
                "\"discountType\":\"PERCENTAGE\",\"value\":10", "\"discountType\":\"FIXED_AMOUNT\",\"value\":" + value);
    }

    /** Sends a create request and returns the new voucher's ID. */
    public static UUID idOf(MockMvc mvc, MockHttpServletRequestBuilder create) throws Exception {
        String json = mvc.perform(create).andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(json, "$.id"));
    }
}
