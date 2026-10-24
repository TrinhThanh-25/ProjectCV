package com.example.demo.shop.controller;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.common.PaginationTestData.pageResponse;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.shop.service.ShopService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(ShopController.class)
class ShopControllerTest extends ControllerTestSupport {

    @MockitoBean
    ShopService shopService;

    @MockitoBean
    ProductService productService;

    @Test
    void getShop_shouldReturnUnauthorized_whenUserIsAnonymous() throws Exception {
        TestSecurityContextHolder.clearContext();
        mvc.perform(get("/api/shops/2"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(shopService, productService);
    }

    @Test
    void getShop_shouldReturnOkWithAuthenticatedUserContext() throws Exception {
        ShopResponse response = ShopResponse.builder().id(2L).build();
        when(shopService.getShop(1L, 2L)).thenReturn(response);
        mvc.perform(get("/api/shops/2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(2));

        verify(shopService).getShop(1L, 2L);
    }

    @Test
    void getShop_shouldReturnNotFound_whenShopDoesNotExist() throws Exception {
        when(shopService.getShop(1L, 2L)).thenThrow(new ResourceNotFoundException("Shop"));
        mvc.perform(get("/api/shops/2"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Shop"));
    }

    @Test
    void getShopProducts_shouldReturnOkWithShopProducts() throws Exception {
        ProductCardResponse response = new ProductCardResponse();
        response.setId(3L);
        when(productService.getProductsForShop(2L, pageable())).thenReturn(pageResponse(List.of(response)));
        mvc.perform(get("/api/shops/2/products"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(3));

        verify(productService).getProductsForShop(2L, pageable());
    }
}
