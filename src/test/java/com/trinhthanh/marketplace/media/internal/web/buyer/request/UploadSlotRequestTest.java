package com.trinhthanh.marketplace.media.internal.web.buyer.request;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The content type is bounded by its pattern, so it always fits {@code varchar(16)} of {@code images}. */
class UploadSlotRequestTest {

    /** The column size in the media migration; persistence.md#tables-and-columns says the DTO limit matches it. */
    private static final int COLUMN_LENGTH = 16;

    private static final Validator VALIDATOR =
            Validation.buildDefaultValidatorFactory().getValidator();

    private static boolean valid(String contentType) {
        return VALIDATOR.validate(new UploadSlotRequest(contentType, 1L)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"image/jpeg", "image/png", "image/webp"})
    @DisplayName("every accepted content type fits the column")
    void acceptedTypesFitTheColumn(String contentType) {
        // when / then
        assertThat(valid(contentType)).isTrue();
        assertThat(contentType.length()).isLessThanOrEqualTo(COLUMN_LENGTH);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "image/png\n",
                "image/png ",
                "xx image/png",
                "image/png;charset=utf-8-and-a-lot-more",
                "image/jpegimage/jpeg",
                "image/gif"
            })
    @DisplayName("a content type with anything around an accepted one, or a longer one, is refused")
    void anythingElseIsRefused(String contentType) {
        // when / then
        assertThat(valid(contentType)).isFalse();
    }

    @Test
    @DisplayName("a content type longer than the column is refused")
    void longerThanTheColumnIsRefused() {
        // when / then
        assertThat(valid("image/png" + "x".repeat(COLUMN_LENGTH))).isFalse();
    }
}
