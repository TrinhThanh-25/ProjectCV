package com.trinhthanh.marketplace.testsupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Arranges a Seller with a Shop and a HIDDEN Product through the API, for the catalog race tests. */
public final class CatalogFixtures {

    private CatalogFixtures() {}

    /** A Seller, their Product (HIDDEN, one confirmed Image), and the Product's one Variant (3 on hand, no Options). */
    public record Setup(Tokens seller, UUID product, UUID variant, UUID image) {}

    public static Setup hiddenProduct(MockMvc mvc, IdentityDb db, ConfirmedImages images) throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        return hiddenProductOf(mvc, seller, images);
    }

    /** Another Product (with its own Variant) of an existing Seller. */
    public static Setup hiddenProductOf(MockMvc mvc, Tokens seller, ConfirmedImages images) throws Exception {
        UUID image = images.confirmedJpeg(seller);
        String created = mvc.perform(post("/api/v1/seller/products")
                        .header(HttpHeaders.AUTHORIZATION, seller.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Áo","categoryId":"%s","imageIds":["%s"]}""".formatted(SeededCategories.LEAF, image)))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID product = UUID.fromString(JsonPath.read(created, "$.id"));
        UUID variant = CatalogSupport.createSimpleVariant(
                mvc, seller, product, "SKU-" + product.toString().substring(0, 8), 3);
        return new Setup(seller, product, variant, image);
    }

    public static MockHttpServletRequestBuilder action(Setup s, String action) {
        return post("/api/v1/seller/products/" + s.product() + "/" + action)
                .header(HttpHeaders.AUTHORIZATION, s.seller().bearer());
    }
}
