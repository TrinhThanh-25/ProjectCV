package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.awaitility.Awaitility;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Drives a Seller's Product to the public pages and waits for the projection, which is eventually consistent. */
public final class StorefrontSupport {

    private StorefrontSupport() {}

    /** A Product with these Images (first one first) in the seeded leaf Category, and its ID. */
    public static UUID createProduct(MockMvc mvc, Tokens seller, String name, List<UUID> imageIds) throws Exception {
        return UUID.fromString(JsonPath.read(createProductBody(mvc, seller, name, imageIds), "$.id"));
    }

    public static String createProductBody(MockMvc mvc, Tokens seller, String name, List<UUID> imageIds)
            throws Exception {
        return createProductBody(mvc, seller, name, imageIds, SeededCategories.LEAF);
    }

    public static String createProductBody(
            MockMvc mvc, Tokens seller, String name, List<UUID> imageIds, UUID categoryId) throws Exception {
        return mvc.perform(post("/api/v1/seller/products")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productBody(name, imageIds)
                                .replace(SeededCategories.LEAF.toString(), categoryId.toString())))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    public static String productBody(String name, List<UUID> imageIds) {
        String ids = imageIds.stream().map(id -> "\"" + id + "\"").collect(Collectors.joining(","));
        return """
                {"name":"%s","description":"A description","categoryId":"%s","imageIds":[%s]}""".formatted(name, SeededCategories.LEAF, ids);
    }

    public static void publish(MockMvc mvc, Tokens seller, UUID productId) throws Exception {
        mvc.perform(post("/api/v1/seller/products/" + productId + "/publish")
                .header(HttpHeaders.AUTHORIZATION, seller.bearer()));
    }

    public static void hide(MockMvc mvc, Tokens seller, UUID productId) throws Exception {
        mvc.perform(post("/api/v1/seller/products/" + productId + "/hide")
                .header(HttpHeaders.AUTHORIZATION, seller.bearer()));
    }

    public static void rename(MockMvc mvc, Tokens seller, UUID productId, String name, List<UUID> imageIds)
            throws Exception {
        mvc.perform(put("/api/v1/seller/products/" + productId)
                .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(productBody(name, imageIds)));
    }

    /** Creates a Product of one Variant (no Options) with its own Image, publishes it and returns its Slug. */
    public static String publishedProduct(MockMvc mvc, ConfirmedImages images, Tokens seller, String name)
            throws Exception {
        String body = createProductBody(mvc, seller, name, List.of(images.confirmedJpeg(seller)));
        UUID id = UUID.fromString(JsonPath.read(body, "$.id"));
        CatalogSupport.createSimpleVariant(mvc, seller, id, "SKU-" + id, 5);
        publish(mvc, seller, id);
        return JsonPath.read(body, "$.slug");
    }

    /** Like {@link #publishedProduct} with a chosen Category, VND price and On-hand quantity; returns the Slug. */
    public static String listedProduct(
            MockMvc mvc, ConfirmedImages images, Tokens seller, String name, UUID categoryId, String price, int onHand)
            throws Exception {
        String body = createProductBody(mvc, seller, name, List.of(images.confirmedJpeg(seller)), categoryId);
        UUID id = UUID.fromString(JsonPath.read(body, "$.id"));
        mvc.perform(CatalogSupport.variantRequest(
                seller, id, CatalogSupport.variantBody(List.of(), "SKU-" + id, price, null, onHand)));
        publish(mvc, seller, id);
        return JsonPath.read(body, "$.slug");
    }

    public static int pageStatus(MockMvc mvc, String slug) throws Exception {
        return mvc.perform(get("/api/v1/products/" + slug))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    /** Waits (at most 5 s, NFR 5) until the Product page answers with this status, then returns its body. */
    public static String awaitPage(MockMvc mvc, String slug, int status) throws Exception {
        Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> pageStatus(mvc, slug) == status);
        return mvc.perform(get("/api/v1/products/" + slug))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }
}
