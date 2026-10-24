package com.example.demo.catalog.controller;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.common.PaginationTestData.pageResponse;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.common.response.PageResponse;
import com.example.demo.config.ControllerTestSupport;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(ProductController.class)
class ProductControllerTest extends ControllerTestSupport {

    @MockitoBean
    ProductService productService;

    @Test
    void getProducts_shouldReturnOkWithProductCards() throws Exception {
        ProductCardResponse card = new ProductCardResponse();
        card.setId(3L);
        when(productService.getProducts(pageable())).thenReturn(pageResponse(List.of(card)));
        mvc.perform(get("/api/products"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(3));
    }

    @Test
    void getProducts_shouldReturnPageMetadataAndPassApprovedSort_whenPaginationIsSpecified() throws Exception {
        ProductCardResponse card = new ProductCardResponse();
        card.setId(3L);
        Pageable request = PageRequest.of(2, 5, Sort.by(Sort.Direction.ASC, "productName", "id"));
        when(productService.getProducts(request)).thenReturn(
            new PageResponse<>(List.of(card), 2, 5, 16, 4, false, false)
        );

        mvc.perform(get("/api/products").param("page", "2").param("size", "5").param("sort", "productName,asc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(3))
            .andExpect(jsonPath("$.page").value(2))
            .andExpect(jsonPath("$.size").value(5))
            .andExpect(jsonPath("$.totalElements").value(16))
            .andExpect(jsonPath("$.totalPages").value(4))
            .andExpect(jsonPath("$.first").value(false))
            .andExpect(jsonPath("$.last").value(false));

        verify(productService).getProducts(request);
    }

    @ParameterizedTest(name = "accepted size={0}")
    @ValueSource(ints = { 1, 100 })
    void getProducts_shouldAcceptPageSizeBoundaries(int size) throws Exception {
        Pageable request = PageRequest.of(0, size, Sort.by(Sort.Direction.DESC, "id"));
        when(productService.getProducts(request)).thenReturn(
            new PageResponse<>(List.of(), 0, size, 0, 0, true, true)
        );

        mvc.perform(get("/api/products").param("size", Integer.toString(size)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isEmpty())
            .andExpect(jsonPath("$.size").value(size))
            .andExpect(jsonPath("$.totalElements").value(0));

        verify(productService).getProducts(request);
    }

    @ParameterizedTest(name = "sort={0}")
    @CsvSource({ "productName,ASC", "'productName,asc',ASC", "'productName,DESC',DESC" })
    void getProducts_shouldBindSpringSortAndPreserveTieBreaker(String sort, Sort.Direction direction) throws Exception {
        Pageable request = PageRequest.of(0, 20, Sort.by(direction, "productName").and(Sort.by("id")));
        when(productService.getProducts(request)).thenReturn(pageResponse(List.of()));

        mvc.perform(get("/api/products").param("sort", sort)).andExpect(status().isOk());

        verify(productService).getProducts(request);
    }

    @Test
    void getProducts_shouldPreserveMultipleSortExpressions() throws Exception {
        Pageable request = PageRequest.of(0, 20, Sort.by("id").and(Sort.by(Sort.Direction.DESC, "productName")));
        when(productService.getProducts(request)).thenReturn(pageResponse(List.of()));

        mvc.perform(get("/api/products").param("sort", "id,asc", "productName,desc"))
            .andExpect(status().isOk());

        verify(productService).getProducts(request);
    }

    @Test
    void getProduct_shouldReturnOkWithProductDetail() throws Exception {
        ProductDetailResponse detail = new ProductDetailResponse();
        detail.setId(3L);
        when(productService.getProduct(3L)).thenReturn(detail);
        mvc.perform(get("/api/products/3"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(3));
    }

    @Test
    void getProduct_shouldReturnNotFound_whenProductDoesNotExist() throws Exception {
        when(productService.getProduct(3L)).thenThrow(new ResourceNotFoundException("Product"));
        mvc.perform(get("/api/products/3"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Product"));
    }

    @Test
    void getProduct_shouldReturnBadRequest_whenProductIdIsInvalid() throws Exception {
        mvc.perform(get("/api/products/bad")).andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void getProductVariants_shouldReturnOkWithVariants() throws Exception {
        ProductVariantResponse response = new ProductVariantResponse();
        response.setId(4L);
        when(productService.getProductVariants(3L)).thenReturn(List.of(response));
        mvc.perform(get("/api/products/3/variants"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(4));

        verify(productService).getProductVariants(3L);
    }
}
