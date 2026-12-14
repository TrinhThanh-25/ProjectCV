package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Drives the Option and Variant endpoints of a Seller's Product for tests that need them. */
public final class CatalogSupport {

    private CatalogSupport() {}

    private static String quoted(List<?> items) {
        return items.stream().map(item -> "\"" + item + "\"").collect(Collectors.joining(","));
    }

    public static MockHttpServletRequestBuilder optionRequest(Tokens seller, UUID productId, String body) {
        return post("/api/v1/seller/products/" + productId + "/options")
                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    public static String optionBody(String name, String... values) {
        return """
                {"name":"%s","values":[%s]}""".formatted(name, quoted(List.of(values)));
    }

    /** Creates an Option and returns its response body. */
    public static String createOption(MockMvc mvc, Tokens seller, UUID productId, String name, String... values)
            throws Exception {
        return mvc.perform(optionRequest(seller, productId, optionBody(name, values)))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    /** The value IDs of an Option response, in order. */
    public static List<UUID> valueIds(String optionBody) {
        List<String> ids = JsonPath.read(optionBody, "$.values[*].id");
        return ids.stream().map(UUID::fromString).toList();
    }

    public static MockHttpServletRequestBuilder variantRequest(Tokens seller, UUID productId, String body) {
        return post("/api/v1/seller/products/" + productId + "/variants")
                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    public static MockHttpServletRequestBuilder variantPut(
            Tokens seller, UUID productId, Object variantId, String body) {
        return put("/api/v1/seller/products/" + productId + "/variants/" + variantId)
                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    /** A Variant body with a VND price; {@code imageId} and {@code onHand} are left out when null. */
    public static String variantBody(
            List<?> optionValueIds, String sku, String amount, @Nullable UUID imageId, @Nullable Integer onHand) {
        return """
                {"optionValueIds":[%s],"sku":"%s","price":{"amount":"%s","currency":"VND"}%s%s}""".formatted(
                        quoted(optionValueIds),
                        sku,
                        amount,
                        imageId == null ? "" : ",\"imageId\":\"" + imageId + "\"",
                        onHand == null ? "" : ",\"onHand\":" + onHand);
    }

    /** The body of a Variant {@code PUT}: SKU, price, optional Image and the required On-hand quantity. */
    public static String variantPutBody(String sku, String amount, @Nullable UUID imageId, int onHand) {
        return """
                {"sku":"%s","price":{"amount":"%s","currency":"VND"}%s,"onHand":%d}""".formatted(sku, amount, imageId == null ? "" : ",\"imageId\":\"" + imageId + "\"", onHand);
    }

    /** Creates a Variant of a Product that has no Options, with this SKU and On-hand quantity, and returns its ID. */
    public static UUID createSimpleVariant(MockMvc mvc, Tokens seller, UUID productId, String sku, int onHand)
            throws Exception {
        String body = mvc.perform(
                        variantRequest(seller, productId, variantBody(List.of(), sku, "100000", null, onHand)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    public static MockHttpServletRequestBuilder optionPut(Tokens seller, UUID productId, Object optionId, String body) {
        return put("/api/v1/seller/products/" + productId + "/options/" + optionId)
                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    public static MockHttpServletRequestBuilder optionDelete(Tokens seller, UUID productId, Object optionId) {
        return delete("/api/v1/seller/products/" + productId + "/options/" + optionId)
                .header(HttpHeaders.AUTHORIZATION, seller.bearer());
    }

    public static MockHttpServletRequestBuilder variantDelete(Tokens seller, UUID productId, Object variantId) {
        return delete("/api/v1/seller/products/" + productId + "/variants/" + variantId)
                .header(HttpHeaders.AUTHORIZATION, seller.bearer());
    }

    /** An Option {@code PUT} body from raw value entries, each {@code {"id":..,"value":..}} or {@code {"value":..}}. */
    public static String optionPutBody(String name, String... valueEntries) {
        return """
                {"name":"%s","values":[%s]}""".formatted(name, String.join(",", valueEntries));
    }

    public static String keep(Object id, String value) {
        return """
                {"id":"%s","value":"%s"}""".formatted(id, value);
    }

    public static String add(String value) {
        return """
                {"value":"%s"}""".formatted(value);
    }
}
