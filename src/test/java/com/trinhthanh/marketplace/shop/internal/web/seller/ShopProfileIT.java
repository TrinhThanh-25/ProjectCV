package com.trinhthanh.marketplace.shop.internal.web.seller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Replacing the Shop profile (seller-shop, ticket 04, stories 16-21). */
@IntegrationTest
@AutoConfigureMockMvc
class ShopProfileIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final JdbcTemplate jdbc;
    private final ImageUrls imageUrls;

    ShopProfileIT(MockMvc mvc, JdbcTemplate jdbc, ImageUrls imageUrls) {
        this.imageUrls = imageUrls;
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.jdbc = jdbc;
    }

    private Tokens seller() throws Exception {
        return SellerSupport.registerSeller(mvc, db, AuthSupport.newEmail());
    }

    private Tokens sellerWithShop(String name) throws Exception {
        Tokens seller = seller();
        assertThat(SellerSupport.createShop(mvc, seller, name)).isEqualTo(201);
        return seller;
    }

    private static MockHttpServletRequestBuilder replace(Tokens caller, String body) {
        return put("/api/v1/seller/shop")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static String body(String name, String extra) {
        return """
                {"name":"%s","addressLine":"%s"%s}""".formatted(name, SellerSupport.ADDRESS, extra);
    }

    @Test
    @DisplayName("PUT replaces name, description and address line, and the slug stays")
    void replacesProfileAndKeepsSlug() throws Exception {
        Tokens seller = sellerWithShop("Old Name");

        mvc.perform(replace(seller, """
                        {"name":" New Name ","description":" Fresh ","addressLine":"99 Le Loi, District 1, Ho Chi Minh City"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.slug").value("old-name"))
                .andExpect(jsonPath("$.description").value("Fresh"))
                .andExpect(jsonPath("$.addressLine").value("99 Le Loi, District 1, Ho Chi Minh City"));
        mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.slug").value("old-name"));
        // renaming to the same name in another case is the Shop's own name, not a clash
        mvc.perform(replace(seller, body("NEW NAME", ""))).andExpect(status().isOk());
        // validation is the same as create
        mvc.perform(replace(seller, body("", ""))).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Each invalid field on PUT is 400 VALIDATION_FAILED and the profile is unchanged")
    void invalidInputIsRejectedOnPut() throws Exception {
        // given
        Tokens seller = sellerWithShop("Valid Shop");
        String before = mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String address = ",\"addressLine\":\"" + SellerSupport.ADDRESS + "\"";

        // when / then
        for (String bad : new String[] {
            "{\"name\":\"\"" + address + "}",
            "{\"name\":\"   \"" + address + "}",
            "{\"name\":\"" + "n".repeat(101) + "\"" + address + "}",
            "{\"name\":\"ok\",\"description\":\"" + "d".repeat(2001) + "\"" + address + "}",
            "{\"name\":\"ok\",\"addressLine\":\"" + "a".repeat(11) + "\"}",
            "{\"name\":\"ok\",\"addressLine\":\" " + "a".repeat(10) + " \"}",
            "{\"name\":\"ok\",\"addressLine\":\"" + "a".repeat(256) + "\"}",
            "{\"name\":\"ok\"}",
            "{}",
        }) {
            mvc.perform(replace(seller, bad))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        String after = mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(after).isEqualTo(before);
    }

    @Test
    @DisplayName("Renaming to another Shop's name in any case is 409 SHOP_NAME_TAKEN and the profile is unchanged")
    void renameToTakenNameIsRefused() throws Exception {
        sellerWithShop("Taken Name");
        Tokens seller = sellerWithShop("Mine");

        mvc.perform(replace(seller, body("TAKEN name", ",\"description\":\"keep\"")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SHOP_NAME_TAKEN"));
        mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.name").value("Mine"))
                .andExpect(jsonPath("$.description").value(nullValue()));
    }

    @Test
    @DisplayName("Logo and banner are set and cleared, and the Images are never deleted")
    void setsAndClearsLogoAndBanner() throws Exception {
        Tokens seller = sellerWithShop("Pics");
        UUID logo = images.confirmedJpeg(seller);
        UUID banner = images.confirmedJpeg(seller);

        mvc.perform(replace(
                        seller,
                        body("Pics", ",\"logoImageId\":\"%s\",\"bannerImageId\":\"%s\"".formatted(logo, banner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logo.id").value(logo.toString()))
                .andExpect(jsonPath("$.logo.urls.full")
                        .value(imageUrls.of(logo).urls().full()))
                .andExpect(jsonPath("$.logo.urls.md")
                        .value(imageUrls.of(logo).urls().md()))
                .andExpect(jsonPath("$.logo.urls.sm")
                        .value(imageUrls.of(logo).urls().sm()))
                .andExpect(jsonPath("$.banner.id").value(banner.toString()))
                .andExpect(jsonPath("$.banner.urls.full")
                        .value(imageUrls.of(banner).urls().full()))
                .andExpect(jsonPath("$.banner.urls.md")
                        .value(imageUrls.of(banner).urls().md()))
                .andExpect(jsonPath("$.banner.urls.sm")
                        .value(imageUrls.of(banner).urls().sm()));
        // omitting both clears them
        mvc.perform(replace(seller, body("Pics", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logo").value(nullValue()))
                .andExpect(jsonPath("$.banner").value(nullValue()));
        assertThat(jdbc.queryForObject("select count(*) from images where id in (?, ?)", Integer.class, logo, banner))
                .isEqualTo(2);
        // the cleared Image can be set again, and null clears too
        mvc.perform(replace(seller, body("Pics", ",\"logoImageId\":\"%s\"".formatted(logo))))
                .andExpect(jsonPath("$.logo.id").value(logo.toString()));
        mvc.perform(replace(seller, body("Pics", ",\"logoImageId\":null")))
                .andExpect(jsonPath("$.logo").value(nullValue()));
    }

    @Test
    @DisplayName("Another User's, PENDING and unknown Images are 422 MEDIA_IMAGE_NOT_USABLE and nothing changes")
    void unusableImageIs422() throws Exception {
        Tokens seller = sellerWithShop("Strict");
        UUID others = images.confirmedJpeg(seller());
        UUID pending = images.pendingJpeg(seller);

        for (UUID image : new UUID[] {others, pending, UUID.randomUUID()}) {
            mvc.perform(replace(seller, body("Renamed", ",\"bannerImageId\":\"%s\"".formatted(image))))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("MEDIA_IMAGE_NOT_USABLE"));
        }
        mvc.perform(get("/api/v1/seller/shop").header(HttpHeaders.AUTHORIZATION, seller.bearer()))
                .andExpect(jsonPath("$.name").value("Strict"));
    }

    @Test
    @DisplayName("PUT with no Shop is 404 SHOP_NOT_FOUND, and without the SELLER role 403")
    void noShopOrNoSellerRole() throws Exception {
        mvc.perform(replace(seller(), body("X", "")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
        mvc.perform(replace(AuthSupport.registerMobile(mvc), body("X", ""))).andExpect(status().isForbidden());
    }
}
