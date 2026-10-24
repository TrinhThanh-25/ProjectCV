package com.example.demo.common.converter;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.common.response.PageResponse;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.junit.jupiter.api.Test;

class PageConverterTest {

    @Test
    void toResponse_shouldUseContentAndMetadataFromMappedPage() {
        PageImpl<String> page = new PageImpl<>(List.of("mapped"), PageRequest.of(1, 1), 3);

        PageResponse<String> result = PageConverter.toResponse(page);

        assertThat(result).isEqualTo(new PageResponse<>(List.of("mapped"), 1, 1, 3, 3, false, false));
    }

    @ParameterizedTest(name = "page={0}, total={1}, first={3}, last={4}")
    @CsvSource({ "0,5,3,true,false", "1,5,3,false,false", "2,5,3,false,true", "3,5,3,false,true", "0,0,0,true,true" })
    void toResponse_shouldPreserveMetadataAndConvertedContent(
        int number, long total, int pages, boolean first, boolean last
    ) {
        List<Long> entities = (long) number * 2 < total ? List.of(7L) : List.of();
        List<String> content = entities.isEmpty() ? List.of() : List.of("mapped");
        PageImpl<Long> source = new PageImpl<>(entities, PageRequest.of(number, 2), total);

        PageResponse<String> result = PageConverter.toResponse(source, content);

        assertThat(result.content()).containsExactlyElementsOf(content);
        assertThat(result.page()).isEqualTo(number);
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.totalElements()).isEqualTo(total);
        assertThat(result.totalPages()).isEqualTo(pages);
        assertThat(result.first()).isEqualTo(first);
        assertThat(result.last()).isEqualTo(last);
    }
}
