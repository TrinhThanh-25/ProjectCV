package com.example.demo.common.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.common.exception.BusinessValidationException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

class PaginationSupportTest {

    private static final Map<String, String> FIELDS = Map.of(
        "id", "id", "title", "platformVoucher.title", "createdAt", "createdAt"
    );

    @ParameterizedTest
    @ValueSource(strings = { "ASC", "DESC" })
    void prepare_shouldMapPublicFieldAndAppendAscendingId(Sort.Direction direction) {
        Pageable input = PageRequest.of(2, 5, Sort.by(direction, "title"));

        Pageable result = PaginationSupport.prepare(input, FIELDS, new LinkedMultiValueMap<>());

        assertThat(result.getPageNumber()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(5);
        assertThat(result.getSort()).containsExactly(
            new Sort.Order(direction, "platformVoucher.title"), Sort.Order.asc("id")
        );
    }

    @Test
    void prepare_shouldPreserveMultipleSortFieldsAndExplicitIdDirection() {
        Pageable input = PageRequest.of(0, 20, Sort.by(Sort.Order.desc("title"), Sort.Order.desc("id")));
        MultiValueMap<String, String> parameters = new LinkedMultiValueMap<>();
        parameters.add("sort", "title,desc");
        parameters.add("sort", "id,desc");

        assertThat(PaginationSupport.prepare(input, FIELDS, parameters).getSort())
            .containsExactly(Sort.Order.desc("platformVoucher.title"), Sort.Order.desc("id"));
    }

    @Test
    void prepare_shouldRemoveDuplicateMappedProperties() {
        Pageable input = PageRequest.of(0, 20, Sort.by("title", "title", "id", "id"));

        assertThat(PaginationSupport.prepare(input, FIELDS, new LinkedMultiValueMap<>()).getSort())
            .containsExactly(Sort.Order.asc("platformVoucher.title"), Sort.Order.asc("id"));
    }

    @Test
    void prepare_shouldAppendRootId_whenPublicIdReferencesAnotherEntity() {
        Pageable input = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "id"));

        assertThat(PaginationSupport.prepare(input, Map.of("id", "product.id"), new LinkedMultiValueMap<>()).getSort())
            .containsExactly(Sort.Order.desc("product.id"), Sort.Order.asc("id"));
    }

    @Test
    void prepare_shouldUseDefaultSort_whenUnsorted() {
        Pageable result = PaginationSupport.prepare(PageRequest.of(0, 20), FIELDS, new LinkedMultiValueMap<>());

        assertThat(result.getSort()).containsExactly(Sort.Order.desc("id"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "password", "platformVoucher.title" })
    void prepare_shouldRejectUnapprovedField(String property) {
        Pageable input = PageRequest.of(0, 20, Sort.by(property));

        assertThatThrownBy(() -> PaginationSupport.prepare(input, FIELDS, new LinkedMultiValueMap<>()))
            .isInstanceOf(BusinessValidationException.class);
    }

    @ParameterizedTest
    @CsvSource({ "0,1", "0,100", "2,20" })
    void prepare_shouldPreserveValidPageBounds(int page, int size) {
        Pageable input = PageRequest.of(page, size, Sort.by("id"));

        Pageable result = PaginationSupport.prepare(input, FIELDS, new LinkedMultiValueMap<>());

        assertThat(result.getPageNumber()).isEqualTo(page);
        assertThat(result.getPageSize()).isEqualTo(size);
    }

    @ParameterizedTest
    @CsvSource({
        "sort,...", "sort,'.,desc'", "sort,asc", "sort,DESC", "sort,ignorecase",
        "sort,' id,asc'", "sort,'id ,asc'", "sort,'id, desc'", "sort,'id,desc '",
        "page,-1", "page,invalid", "size,-1", "page,2147483648", "page,''", "size,''",
        "sort,''", "sort,'id,'", "sort,'id,asc,id,desc'", "size,0", "size,101", "size,invalid",
        "sort,'password,asc'", "sort,'id,invalid'", "sort,'id,asc,other'"
    })
    void prepare_shouldRejectInvalidRawParameters_evenWhenSpringHasNormalizedThem(String name, String value) {
        MultiValueMap<String, String> parameters = new LinkedMultiValueMap<>();
        parameters.add(name, value);

        assertThatThrownBy(() -> PaginationSupport.prepare(PageRequest.of(0, 20), FIELDS, parameters))
            .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void prepare_shouldRejectUnpagedRequests() {
        assertThatThrownBy(() -> PaginationSupport.prepare(Pageable.unpaged(), FIELDS, new LinkedMultiValueMap<>()))
            .isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void prepare_shouldRejectOversizedPages() {
        assertThatThrownBy(() -> PaginationSupport.prepare(PageRequest.of(0, 101), FIELDS, new LinkedMultiValueMap<>()))
            .isInstanceOf(BusinessValidationException.class);
    }
}
