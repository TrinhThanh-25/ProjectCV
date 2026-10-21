package com.example.demo.catalog.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.dto.response.ProductDetailResponse;
import com.example.demo.catalog.dto.response.ProductVariantResponse;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ControllerTestSupport;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(ProductController.class)
class ProductControllerTest extends ControllerTestSupport {

    @MockitoBean
    ProductService productService;

    @Test
    void getProducts_shouldReturnOkWithProductCards() throws Exception {
        ProductCardResponse card = new ProductCardResponse();
        card.setId(3L);
        when(productService.getProducts()).thenReturn(List.of(card));
        mvc.perform(get("/api/products"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(3));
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
