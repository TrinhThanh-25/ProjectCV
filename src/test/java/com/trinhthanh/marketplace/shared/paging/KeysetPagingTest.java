package com.trinhthanh.marketplace.shared.paging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class KeysetPagingTest {

    @Test
    @DisplayName("Defaults to the first page with size 20 when the parameters are absent")
    void appliesDefaults() {
        // when
        KeysetPageRequest request = KeysetPageRequest.of(null, null);

        // then
        assertThat(request.cursor()).isNull();
        assertThat(request.size()).isEqualTo(20);
    }

    @Test
    @DisplayName("Keeps an opaque cursor as given")
    void keepsCursor() {
        // then
        assertThat(KeysetPageRequest.of("abc123", 50).cursor()).isEqualTo("abc123");
    }

    @ParameterizedTest(name = "cursor \"{0}\"")
    @DisplayName("Treats a blank cursor as the first page")
    @ValueSource(strings = {"", "  "})
    void blankCursorIsFirstPage(String cursor) {
        // then
        assertThat(KeysetPageRequest.of(cursor, null).cursor()).isNull();
    }

    @ParameterizedTest(name = "size {0}")
    @DisplayName("Rejects a size outside 1..100")
    @ValueSource(ints = {0, -1, 101})
    void rejectsBadSize(int size) {
        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> KeysetPageRequest.of(null, size));
        assertThatIllegalArgumentException().isThrownBy(() -> new KeysetPageRequest(null, size));
    }

    @Test
    @DisplayName("Maps the content and keeps the next cursor")
    void mapsContent() {
        // given
        KeysetPage<Integer> page = new KeysetPage<>(List.of(1, 2), "next");

        // when
        KeysetPage<String> mapped = page.map(n -> "n" + n);

        // then
        assertThat(mapped.content()).containsExactly("n1", "n2");
        assertThat(mapped.nextCursor()).isEqualTo("next");
    }

    @Test
    @DisplayName("Has no next cursor on the last page")
    void lastPageHasNoCursor() {
        // then
        assertThat(new KeysetPage<>(List.of("a"), null).nextCursor()).isNull();
    }
}
