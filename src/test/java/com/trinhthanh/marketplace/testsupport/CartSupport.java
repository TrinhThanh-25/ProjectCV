package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Arranges ACTIVE Products with Stock through the Seller API, and builds the Cart requests of a Buyer. */
public final class CartSupport {

    public static final String BASE = "/api/v1/me/cart";

    private CartSupport() {}

    /** A Seller and one of their ACTIVE Products with its Variants (3 on hand each, 100000 VND). */
    public record Listed(Tokens seller, UUID product, List<UUID> variants) {

        public UUID variant() {
            return variants.get(0);
        }

        /** The SKU {@link #listed} and {@link #withVariants} give the Variant at this index. */
        public String sku(int index) {
            return "SKU-" + product + "-" + index;
        }
    }

    /** A new Seller with a Shop and one ACTIVE Product with one Variant. */
    public static Listed listed(MockMvc mvc, IdentityDb db, ConfirmedImages images) throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        return withVariants(mvc, seller, images.confirmedJpeg(seller), 1);
    }

    /** An ACTIVE Product of this Seller with one Variant. */
    public static Listed listedOf(MockMvc mvc, Tokens seller, ConfirmedImages images) throws Exception {
        return withVariants(mvc, seller, images.confirmedJpeg(seller), 1);
    }

    /** An ACTIVE Product of this Seller with {@code count} (at most 20) Variants, one per value of a Size Option. */
    public static Listed withVariants(MockMvc mvc, Tokens seller, UUID image, int count) throws Exception {
        String created = mvc.perform(post("/api/v1/seller/products")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Áo %s","categoryId":"%s","imageIds":["%s"]}""".formatted(UUID.randomUUID(), SeededCategories.LEAF, image)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        if (!created.contains("\"id\"")) {
            throw new AssertionError("create product answered " + created);
        }
        UUID product = UUID.fromString(JsonPath.read(created, "$.id"));
        List<UUID> variants = new ArrayList<>();
        String prefix = "SKU-" + product + "-";
        if (count == 1) {
            variants.add(CatalogSupport.createSimpleVariant(mvc, seller, product, prefix + "0", 3));
        } else {
            String[] sizes = IntStream.range(0, count).mapToObj(i -> "S" + i).toArray(String[]::new);
            List<UUID> valueIds =
                    CatalogSupport.valueIds(CatalogSupport.createOption(mvc, seller, product, "Size", sizes));
            for (int i = 0; i < count; i++) {
                String body = mvc.perform(CatalogSupport.variantRequest(
                                seller,
                                product,
                                CatalogSupport.variantBody(List.of(valueIds.get(i)), prefix + i, "100000", null, 3)))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
                variants.add(UUID.fromString(JsonPath.read(body, "$.id")));
            }
        }
        mvc.perform(post("/api/v1/seller/products/" + product + "/publish")
                .header(HttpHeaders.AUTHORIZATION, seller.bearer()));
        return new Listed(seller, product, variants);
    }

    /** A Product action ({@code hide}, {@code archive}, {@code publish}). */
    public static void productAction(MockMvc mvc, Listed listed, String action) throws Exception {
        mvc.perform(post("/api/v1/seller/products/" + listed.product() + "/" + action)
                .header(HttpHeaders.AUTHORIZATION, listed.seller().bearer()));
    }

    public static void deactivateShop(MockMvc mvc, Tokens seller) throws Exception {
        mvc.perform(post("/api/v1/seller/shop/deactivate").header(HttpHeaders.AUTHORIZATION, seller.bearer()));
    }

    /** Replaces the Variant at {@code index} with this price and On-hand quantity (its SKU stays). */
    public static void replaceVariant(MockMvc mvc, Listed listed, int index, String amount, int onHand)
            throws Exception {
        mvc.perform(CatalogSupport.variantPut(
                listed.seller(),
                listed.product(),
                listed.variants().get(index),
                CatalogSupport.variantPutBody(listed.sku(index), amount, null, onHand)));
    }

    public static void setOnHand(MockMvc mvc, Listed listed, int index, int onHand) throws Exception {
        replaceVariant(mvc, listed, index, "100000", onHand);
    }

    public static MockHttpServletRequestBuilder getCart(Tokens buyer) {
        return get(BASE).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    public static MockHttpServletRequestBuilder add(Tokens buyer, UUID variantId, int quantity) {
        return post(BASE + "/items")
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"variantId":"%s","quantity":%d}""".formatted(variantId, quantity));
    }

    /** Adds and expects it to have worked. */
    public static void addOk(MockMvc mvc, Tokens buyer, UUID variantId, int quantity) throws Exception {
        int status = mvc.perform(add(buyer, variantId, quantity))
                .andReturn()
                .getResponse()
                .getStatus();
        if (status != 200) {
            throw new AssertionError("add answered " + status);
        }
    }

    public static String cartJson(MockMvc mvc, Tokens buyer) throws Exception {
        return mvc.perform(getCart(buyer)).andReturn().getResponse().getContentAsString();
    }

    public static MockHttpServletRequestBuilder setQuantity(Tokens buyer, Object itemId, int quantity) {
        return put(BASE + "/items/" + itemId + "/quantity")
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":" + quantity + "}");
    }

    public static MockHttpServletRequestBuilder changeVariant(Tokens buyer, Object itemId, UUID variantId) {
        return put(BASE + "/items/" + itemId + "/variant")
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"variantId\":\"" + variantId + "\"}");
    }

    public static MockHttpServletRequestBuilder remove(Tokens buyer, Object itemId) {
        return delete(BASE + "/items/" + itemId).header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    public static MockHttpServletRequestBuilder select(Tokens buyer, Object itemId, boolean selected) {
        return put(BASE + "/items/" + itemId + "/selection")
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"selected\":" + selected + "}");
    }

    public static MockHttpServletRequestBuilder selectAll(Tokens buyer, boolean selected) {
        return put(BASE + "/selection")
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"selected\":" + selected + "}");
    }

    /** The ID of the first item of the Buyer's Cart. */
    public static UUID firstItem(MockMvc mvc, Tokens buyer) throws Exception {
        return UUID.fromString(JsonPath.read(cartJson(mvc, buyer), "$.shops[0].items[0].itemId"));
    }

    public static MockHttpServletRequestBuilder applyPlatform(Tokens buyer, Object voucherId) {
        return put(BASE + "/platform-voucher")
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"voucherId\":\"" + voucherId + "\"}");
    }

    public static MockHttpServletRequestBuilder removePlatform(Tokens buyer) {
        return delete(BASE + "/platform-voucher").header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }

    public static MockHttpServletRequestBuilder applyShop(Tokens buyer, Object shopId, Object voucherId) {
        return put(BASE + "/shops/" + shopId + "/voucher")
                .header(HttpHeaders.AUTHORIZATION, buyer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"voucherId\":\"" + voucherId + "\"}");
    }

    public static MockHttpServletRequestBuilder removeShop(Tokens buyer, Object shopId) {
        return delete(BASE + "/shops/" + shopId + "/voucher").header(HttpHeaders.AUTHORIZATION, buyer.bearer());
    }
}
