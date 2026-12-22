package com.trinhthanh.marketplace.shared.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ImageUrlsTest {

    private static final UUID ID = UUID.fromString("0192f7c2-8a4e-7b3d-9c1a-5e6f7a8b9c0d");

    @Test
    @DisplayName("builds the three public URLs from the Image ID and the base URL")
    void buildsTheThreeUrls() {
        // given
        ImageUrls urls = new ImageUrls("https://cdn.example.com");

        // when
        ImageResponse response = urls.of(ID);

        // then
        assertThat(response.id()).isEqualTo(ID);
        assertThat(response.urls().full()).isEqualTo("https://cdn.example.com/images/" + ID + "/full.webp");
        assertThat(response.urls().md()).isEqualTo("https://cdn.example.com/images/" + ID + "/md.webp");
        assertThat(response.urls().sm()).isEqualTo("https://cdn.example.com/images/" + ID + "/sm.webp");
    }

    @Test
    @DisplayName("a trailing slash on the base URL makes no double slash")
    void ignoresATrailingSlash() {
        // when
        ImageResponse response = new ImageUrls("http://localhost:9000/bucket/").of(ID);

        // then
        assertThat(response.urls().sm()).isEqualTo("http://localhost:9000/bucket/images/" + ID + "/sm.webp");
    }

    @Test
    @DisplayName("refuses a blank base URL")
    void refusesABlankBaseUrl() {
        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> new ImageUrls(" "));
    }

    @Test
    @DisplayName("ofNullable is null for no Image ID and the same record as of for an ID")
    void ofNullableFollowsTheId() {
        // given
        ImageUrls urls = new ImageUrls("https://cdn.example.com");

        // when / then
        assertThat(urls.ofNullable(null)).isNull();
        assertThat(urls.ofNullable(ID)).isEqualTo(urls.of(ID));
    }

    @Test
    @DisplayName("the path is the URL suffix for full, md and sm")
    void pathIsTheUrlSuffix() {
        // given
        ImageUrls urls = new ImageUrls("https://cdn.example.com");
        ImageResponse.Urls built = urls.of(ID).urls();

        // when / then
        assertThat(built.full()).isEqualTo("https://cdn.example.com/" + ImageUrls.path(ID, "full"));
        assertThat(built.md()).isEqualTo("https://cdn.example.com/" + ImageUrls.path(ID, "md"));
        assertThat(built.sm()).isEqualTo("https://cdn.example.com/" + ImageUrls.path(ID, "sm"));
    }
}
