package com.trinhthanh.marketplace.user.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Setting, replacing and removing the caller's Avatar (profile-and-avatar, ticket 02, stories 5 to 8). */
@IntegrationTest
@AutoConfigureMockMvc
class AvatarIT {

    private final MockMvc mvc;
    private final ConfirmedImages images;
    private final ImageUrls imageUrls;
    private final JdbcTemplate jdbc;

    AvatarIT(MockMvc mvc, ImageUrls imageUrls, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.images = new ConfirmedImages(mvc);
        this.imageUrls = imageUrls;
        this.jdbc = jdbc;
    }

    private static MockHttpServletRequestBuilder set(Tokens caller, String body) {
        return put("/api/v1/me/profile/avatar")
                .header(HttpHeaders.AUTHORIZATION, caller.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static MockHttpServletRequestBuilder set(Tokens caller, UUID imageId) {
        return set(caller, """
                {"imageId":"%s"}""".formatted(imageId));
    }

    private static MockHttpServletRequestBuilder remove(Tokens caller) {
        return delete("/api/v1/me/profile/avatar").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private static MockHttpServletRequestBuilder read(Tokens caller) {
        return get("/api/v1/me/profile").header(HttpHeaders.AUTHORIZATION, caller.bearer());
    }

    private static int statusOf(String url) throws Exception {
        return HttpClient.newHttpClient()
                .send(HttpRequest.newBuilder(URI.create(url)).GET().build(), BodyHandlers.discarding())
                .statusCode();
    }

    @Test
    @DisplayName(
            "Setting an Avatar returns the Profile with the Image's URLs, each readable; replacing and removing follow")
    void setReplaceAndRemove() throws Exception {
        // given
        Tokens caller = AuthSupport.registerMobile(mvc);
        UUID first = images.confirmedJpeg(caller);
        UUID second = images.confirmedJpeg(caller);

        // when the first is set
        mvc.perform(set(caller, first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar.id").value(first.toString()))
                .andExpect(jsonPath("$.avatar.urls.full")
                        .value(imageUrls.of(first).urls().full()))
                .andExpect(jsonPath("$.avatar.urls.md")
                        .value(imageUrls.of(first).urls().md()))
                .andExpect(jsonPath("$.avatar.urls.sm")
                        .value(imageUrls.of(first).urls().sm()))
                .andExpect(jsonPath("$.displayName").value("Test User"));

        // then each URL is served
        var urls = imageUrls.of(first).urls();
        for (String url : List.of(urls.full(), urls.md(), urls.sm())) {
            assertThat(statusOf(url)).as(url).isEqualTo(200);
        }
        mvc.perform(read(caller)).andExpect(jsonPath("$.avatar.id").value(first.toString()));

        // when it is replaced
        mvc.perform(set(caller, second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar.id").value(second.toString()));
        mvc.perform(read(caller)).andExpect(jsonPath("$.avatar.id").value(second.toString()));

        // when it is removed, twice
        mvc.perform(remove(caller)).andExpect(status().isNoContent());
        mvc.perform(read(caller)).andExpect(jsonPath("$.avatar").value(nullValue()));
        mvc.perform(remove(caller)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Another User's Image, an own PENDING Image and an unknown ID are all 422 MEDIA_IMAGE_NOT_USABLE")
    void unusableImagesAreRefusedTheSameWay() throws Exception {
        // given a caller with an Avatar
        Tokens caller = AuthSupport.registerMobile(mvc);
        Tokens other = AuthSupport.registerMobile(mvc);
        UUID current = images.confirmedJpeg(caller);
        mvc.perform(set(caller, current)).andExpect(status().isOk());

        // when / then
        for (UUID unusable : List.of(images.confirmedJpeg(other), images.pendingJpeg(caller), UUID.randomUUID())) {
            mvc.perform(set(caller, unusable))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("MEDIA_IMAGE_NOT_USABLE"));
        }
        mvc.perform(read(caller)).andExpect(jsonPath("$.avatar.id").value(current.toString()));
    }

    @Test
    @DisplayName("A missing or null imageId is 400 VALIDATION_FAILED")
    void missingImageIdIsRefused() throws Exception {
        Tokens caller = AuthSupport.registerMobile(mvc);

        for (String body : List.of("{}", "{\"imageId\":null}")) {
            mvc.perform(set(caller, body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    @DisplayName("A replaced or removed Image stays confirmed and served")
    void replacedImageStaysConfirmed() throws Exception {
        // given
        Tokens caller = AuthSupport.registerMobile(mvc);
        UUID first = images.confirmedJpeg(caller);
        UUID second = images.confirmedJpeg(caller);
        mvc.perform(set(caller, first)).andExpect(status().isOk());

        // when
        mvc.perform(set(caller, second)).andExpect(status().isOk());
        mvc.perform(remove(caller)).andExpect(status().isNoContent());

        // then both are still confirmed, and the old one can be set again
        for (UUID id : List.of(first, second)) {
            assertThat(jdbc.queryForObject("select status from images where id = ?", String.class, id))
                    .isEqualTo("CONFIRMED");
            assertThat(statusOf(imageUrls.of(id).urls().full())).isEqualTo(200);
        }
        mvc.perform(set(caller, first)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("users.avatar_image_id is indexed")
    void avatarImageIdIsIndexed() {
        Integer count = jdbc.queryForObject(
                "select count(*) from pg_indexes where tablename = 'users' and indexname = 'ix_users_avatar_image_id'",
                Integer.class);

        assertThat(count).isEqualTo(1);
    }

    @Test
    @DisplayName("Both endpoints return 401 without a token")
    void noTokenReturns401() throws Exception {
        mvc.perform(put("/api/v1/me/profile/avatar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"imageId":"%s"}""".formatted(UUID.randomUUID())))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/me/profile/avatar")).andExpect(status().isUnauthorized());
    }
}
