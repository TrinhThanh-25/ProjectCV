package com.trinhthanh.marketplace.shop.internal.web.seller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Creating and reading the caller's Shop (seller-shop, ticket 03). */
@IntegrationTest
@AutoConfigureMockMvc
class SellerShopIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final ImageUrls imageUrls;

    SellerShopIT(MockMvc mvc, JdbcTemplate jdbc, ImageUrls imageUrls) {
        this.imageUrls = imageUrls;
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
    }

    private static MockHttpServletRequestBuilder read(Tokens caller) {
        return get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private static String body(@Nullable String name, @Nullable String description, @Nullable String address) {
        return """
                {"name":%s,"description":%s,"addressLine":%s}""".formatted(json(name), json(description), json(address));
    }

    private static String json(@Nullable String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    @Test
    @DisplayName("A Seller creates a Shop with 201 and no Location, and reads the same Shop back")
    void createsAndReadsShop() throws Exception {
        // given
        Tokens seller = seller();

        // when / then
        String created = mvc.perform(SellerSupport.createShopWithBody(
                        seller, body("  My Shop ", "  Nice things ", SellerSupport.ADDRESS)))
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.name").value("My Shop"))
                .andExpect(jsonPath("$.slug").value("my-shop"))
                .andExpect(jsonPath("$.description").value("Nice things"))
                .andExpect(jsonPath("$.addressLine").value(SellerSupport.ADDRESS))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.logo").value(nullValue()))
                .andExpect(jsonPath("$.banner").value(nullValue()))
                .andExpect(jsonPath("$.createdAt").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String read = mvc.perform(read(seller))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(read).isEqualTo(created);
    }

    @Test
    @DisplayName("A Seller with no Shop gets 404 SHOP_NOT_FOUND")
    void noShopYetIs404() throws Exception {
        mvc.perform(read(seller()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
    }

    @Test
    @DisplayName("A second Shop is refused with 409 SHOP_ALREADY_EXISTS")
    void secondShopIsRefused() throws Exception {
        // given
        Tokens seller = seller();
        assertThat(SellerSupport.createShop(mvc, seller, "First Shop")).isEqualTo(201);

        // when / then
        mvc.perform(SellerSupport.createShopRequest(seller, "Another Shop"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SHOP_ALREADY_EXISTS"));
        mvc.perform(SellerSupport.createShopRequest(seller, "First Shop"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SHOP_ALREADY_EXISTS"));
    }

    @Test
    @DisplayName("Logo and banner are accepted when they are the caller's confirmed Images")
    void createWithLogoAndBanner() throws Exception {
        // given
        Tokens seller = seller();
        UUID logo = images.confirmedJpeg(seller);
        UUID banner = images.confirmedJpeg(seller);

        // when / then
        mvc.perform(SellerSupport.createShopWithBody(seller, """
                        {"name":"Pic Shop","addressLine":"%s","logoImageId":"%s","bannerImageId":"%s"}""".formatted(SellerSupport.ADDRESS, logo, banner)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.logo.id").value(logo.toString()))
                .andExpect(jsonPath("$.logo.urls.full")
                        .value(imageUrls.of(logo).urls().full()))
                .andExpect(jsonPath("$.logo.urls.md")
                        .value(imageUrls.of(logo).urls().md()))
                .andExpect(jsonPath("$.logo.urls.sm")
                        .value(imageUrls.of(logo).urls().sm()))
                .andExpect(jsonPath("$.banner.id").value(banner.toString()))
                .andExpect(jsonPath("$.banner.urls.md")
                        .value(imageUrls.of(banner).urls().md()));
        mvc.perform(read(seller)).andExpect(jsonPath("$.banner.id").value(banner.toString()));
    }

    @Test
    @DisplayName("An unknown, another User's or PENDING Image is 422 MEDIA_IMAGE_NOT_USABLE and no Shop is made")
    void createWithUnusableImageIs422() throws Exception {
        // given
        Tokens seller = seller();
        UUID others = images.confirmedJpeg(seller());
        UUID pending = images.pendingJpeg(seller);

        // when / then
        for (UUID image : new UUID[] {others, pending, UUID.randomUUID()}) {
            mvc.perform(SellerSupport.createShopWithBody(seller, """
                            {"name":"Pic Shop","addressLine":"%s","logoImageId":"%s"}""".formatted(SellerSupport.ADDRESS, image)))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("MEDIA_IMAGE_NOT_USABLE"));
        }
        mvc.perform(read(seller)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("A name taken by another Shop in any case is 409 SHOP_NAME_TAKEN")
    void nameTakenInAnyCase() throws Exception {
        // given
        assertThat(SellerSupport.createShop(mvc, seller(), "Lucky Star")).isEqualTo(201);
        Tokens other = seller();

        // when / then
        mvc.perform(SellerSupport.createShopRequest(other, "LUCKY STAR"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SHOP_NAME_TAKEN"));
        // the other Seller is still free to create one under another name
        assertThat(SellerSupport.createShop(mvc, other, "Lucky Moon")).isEqualTo(201);
    }

    @Test
    @DisplayName("Each boundary of name, description and address line is checked")
    void invalidInputIsRejectedAtEachBoundary() throws Exception {
        // given
        Tokens seller = seller();
        String address12 = "a".repeat(12);

        // when / then: refused
        for (String bad : new String[] {
            body("", null, SellerSupport.ADDRESS),
            body("   ", null, SellerSupport.ADDRESS),
            body("n".repeat(101), null, SellerSupport.ADDRESS),
            body("ok", "d".repeat(2001), SellerSupport.ADDRESS),
            body("ok", null, "a".repeat(11)),
            body("ok", null, " " + "a".repeat(10) + " "),
            body("ok", null, "a".repeat(256)),
            body("ok", null, null),
            "{}",
        }) {
            mvc.perform(SellerSupport.createShopWithBody(seller, bad))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        mvc.perform(read(seller)).andExpect(status().isNotFound());

        // when / then: the limits themselves are accepted, and a blank description is stored as null
        mvc.perform(SellerSupport.createShopWithBody(seller, body("n".repeat(100), "   ", address12)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value(nullValue()));
        Tokens second = seller();
        mvc.perform(SellerSupport.createShopWithBody(second, body("second", "d".repeat(2000), "a".repeat(255))))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("A signed-in User without the SELLER role gets 403")
    void buyerWithoutSellerIs403() throws Exception {
        // given
        Tokens buyer = AuthSupport.registerMobile(mvc);

        // when / then
        mvc.perform(SellerSupport.createShopRequest(buyer, "Nope"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(read(buyer)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("A Vietnamese name gives an ASCII slug")
    void slugFromVietnameseName() throws Exception {
        mvc.perform(SellerSupport.createShopRequest(seller(), "Cửa Hàng Đồ Gốm Việt"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("cua-hang-do-gom-viet"))
                .andExpect(jsonPath("$.name").value("Cửa Hàng Đồ Gốm Việt"));
    }

    @Test
    @DisplayName("Names that fold to one slug get the lowest free suffix")
    void foldedCollisionGetsSuffix() throws Exception {
        // when / then
        mvc.perform(SellerSupport.createShopRequest(seller(), "Hoa Hồng"))
                .andExpect(jsonPath("$.slug").value("hoa-hong"));
        mvc.perform(SellerSupport.createShopRequest(seller(), "Hoa Hong!"))
                .andExpect(jsonPath("$.slug").value("hoa-hong-2"));
        mvc.perform(SellerSupport.createShopRequest(seller(), "hoa--hong?"))
                .andExpect(jsonPath("$.slug").value("hoa-hong-3"));
    }

    @Test
    @DisplayName("Reading the Shop runs a constant number of queries")
    void readRunsConstantQueries() throws Exception {
        // given
        Tokens seller = seller();
        assertThat(SellerSupport.createShop(mvc, seller, "Counted")).isEqualTo(201);

        // when
        int queries = QueryCounter.count(() -> mvc.perform(read(seller)).andExpect(status().isOk()));

        // then: the Shop row, plus whatever the token check needs, and never more than a handful
        assertThat(queries).isLessThanOrEqualTo(2);
    }
}
