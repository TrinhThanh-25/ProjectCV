package com.example.demo.engagement.controller;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.common.exception.BusinessConflictException;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.engagement.service.WishlistService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(WishlistController.class)
class WishlistControllerTest extends ControllerTestSupport {

    @MockitoBean
    WishlistService wishlistService;

    @Test
    void getWishlist_shouldReturnOkForAuthenticatedUser() throws Exception {
        ProductCardResponse response = new ProductCardResponse();
        response.setId(3L);
        when(wishlistService.getWishlist(1L)).thenReturn(List.of(response));
        mvc.perform(get("/api/me/wishlist"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(3));

        verify(wishlistService).getWishlist(1L);
    }

    @Test
    void addProduct_shouldReturnOkForAuthenticatedUser() throws Exception {
        ProductCardResponse response = new ProductCardResponse();
        response.setId(3L);
        when(wishlistService.addProduct(1L, 3L)).thenReturn(response);
        mvc.perform(post("/api/me/wishlist/products/3").with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(3));

        verify(wishlistService).addProduct(1L, 3L);
    }

    @Test
    void addProduct_shouldReturnConflict_whenProductIsAlreadyInWishlist() throws Exception {
        when(wishlistService.addProduct(1L, 3L)).thenThrow(
            new BusinessConflictException("Duplicate")
        );
        mvc.perform(post("/api/me/wishlist/products/3").with(csrf()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Duplicate"));
    }

    @Test
    void removeProduct_shouldReturnNoContent() throws Exception {
        mvc.perform(delete("/api/me/wishlist/products/3").with(csrf())).andExpect(
            status().isNoContent()
        );

        verify(wishlistService).removeProduct(1L, 3L);
    }
}
