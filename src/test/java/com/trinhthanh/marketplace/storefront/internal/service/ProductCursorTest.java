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
            ProductCursor cursor = new ProductCursor(
                    sort, sort == ProductSort.NEWEST ? "2026-12-23T10:00:00.123456Z" : "100000.00", id);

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
    @DisplayName("A cursor made for another sort is refused")
    void cursorOfAnotherSortIsRefused() {
        String cursor = new ProductCursor(ProductSort.PRICE_ASC, "100000.00", id).encode();

        assertThatThrownBy(() -> ProductCursor.decode(cursor, ProductSort.PRICE_DESC))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
