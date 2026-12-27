package com.trinhthanh.marketplace.storefront.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProductCursorTest {

    private final UUID id = UUID.randomUUID();

    @Test
    @DisplayName("A cursor survives a round trip for each sort")
    void roundTrip() {
        for (ProductSort sort : ProductSort.values()) {
            String key = switch (sort) {
                case NEWEST -> "2026-12-23T10:00:00.123456Z";
                case RATING_DESC -> "4.5/2026-12-23T10:00:00.123456Z";
                default -> "100000.00";
            };
            ProductCursor cursor = new ProductCursor(sort, key, id);

            assertThat(ProductCursor.decode(cursor.encode(), sort)).isEqualTo(cursor);
        }
    }

    @Test
    @DisplayName("Input that is not a cursor is refused")
    void tamperedInputIsRefused() {
        String notThreeParts = Base64.getUrlEncoder().encodeToString("newest|x".getBytes(StandardCharsets.UTF_8));
        String badId = Base64.getUrlEncoder().encodeToString("newest|x|not-a-uuid".getBytes(StandardCharsets.UTF_8));

        String badKey =
                Base64.getUrlEncoder().encodeToString(("newest|yesterday|" + id).getBytes(StandardCharsets.UTF_8));

        for (String bad : new String[] {"!!!", "", "bmV3ZXN0", notThreeParts, badId, badKey}) {
            assertThatThrownBy(() -> ProductCursor.decode(bad, ProductSort.NEWEST))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    @DisplayName("An unrated Product's rating cursor key is accepted, a malformed one refused")
    void ratingKey() {
        assertThat(ProductCursor.decode(
                        new ProductCursor(ProductSort.RATING_DESC, "-/2026-12-23T10:00:00Z", id).encode(),
                        ProductSort.RATING_DESC))
                .isNotNull();
        String bad = new ProductCursor(ProductSort.RATING_DESC, "4.5", id).encode();
        assertThatThrownBy(() -> ProductCursor.decode(bad, ProductSort.RATING_DESC))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("A cursor made for another sort is refused")
    void cursorOfAnotherSortIsRefused() {
        String cursor = new ProductCursor(ProductSort.PRICE_ASC, "100000.00", id).encode();

        assertThatThrownBy(() -> ProductCursor.decode(cursor, ProductSort.PRICE_DESC))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
