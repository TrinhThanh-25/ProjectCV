package com.trinhthanh.marketplace.shared.paging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OffsetPagingTest {

    @Test
    @DisplayName("Defaults to page 0 and size 20 when the parameters are absent")
    void appliesDefaults() {
        // when
        OffsetPageRequest request = OffsetPageRequest.of(null, null);

        // then
        assertThat(request).isEqualTo(new OffsetPageRequest(0, 20));
    }

    @Test
    @DisplayName("Computes the row offset from page and size")
    void computesOffset() {
        // then
        assertThat(new OffsetPageRequest(3, 25).offset()).isEqualTo(75);
        assertThat(new OffsetPageRequest(Integer.MAX_VALUE, 100).offset()).isEqualTo(214_748_364_700L);
    }

    @Test
    @DisplayName("Accepts the maximum size of 100")
    void acceptsMaxSize() {
        // then
        assertThat(OffsetPageRequest.of(0, 100).size()).isEqualTo(100);
    }

    @ParameterizedTest(name = "page {0}, size {1}")
    @DisplayName("Rejects a negative page and a size outside 1..100")
    @CsvSource({"-1,20", "0,0", "0,-5", "0,101"})
    void rejectsOutOfRange(int page, int size) {
        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> OffsetPageRequest.of(page, size));
        assertThatIllegalArgumentException().isThrownBy(() -> new OffsetPageRequest(page, size));
    }

    @ParameterizedTest(name = "{0} elements of size 20 make {1} pages")
    @DisplayName("Computes the total page count, rounding up")
    @CsvSource({"0,0", "1,1", "20,1", "21,2", "100,5"})
    void computesTotalPages(long totalElements, int totalPages) {
        // when
        OffsetPage<String> page = OffsetPage.of(List.of(), new OffsetPageRequest(0, 20), totalElements);

        // then
        assertThat(page.page().totalPages()).isEqualTo(totalPages);
        assertThat(page.page().totalElements()).isEqualTo(totalElements);
    }

    @Test
    @DisplayName("Carries the page number and size, and rejects a negative total")
    void carriesPageInfo() {
        // when
        OffsetPage<String> page = OffsetPage.of(List.of("a"), new OffsetPageRequest(2, 10), 21);

        // then
        assertThat(page.page()).isEqualTo(new OffsetPage.PageInfo(2, 10, 21, 3));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> OffsetPage.of(List.of(), new OffsetPageRequest(0, 10), -1));
    }

    @Test
    @DisplayName("Maps the content and keeps the page info")
    void mapsContent() {
        // given
        OffsetPage<Integer> page = OffsetPage.of(List.of(1, 2), new OffsetPageRequest(0, 20), 2);

        // when
        OffsetPage<String> mapped = page.map(n -> "n" + n);

        // then
        assertThat(mapped.content()).containsExactly("n1", "n2");
        assertThat(mapped.page()).isEqualTo(page.page());
    }

    @Test
    @DisplayName("Copies the content so later changes to the source do not leak in")
    void copiesContent() {
        // given
        List<String> source = new ArrayList<>(List.of("a"));
        OffsetPage<String> page = OffsetPage.of(source, new OffsetPageRequest(0, 20), 1);

        // when
        source.add("b");

        // then
        assertThat(page.content()).containsExactly("a");
    }
}
