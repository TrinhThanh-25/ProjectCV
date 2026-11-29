package com.example.demo.common.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.demo.catalog.controller.ProductController;
import com.example.demo.catalog.service.ProductService;
import com.example.demo.common.response.PageResponse;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.engagement.controller.ProductReviewController;
import com.example.demo.engagement.service.ReviewService;
import com.example.demo.order.application.OrderCommandApplicationService;
import com.example.demo.order.controller.OrderController;
import com.example.demo.order.service.OrderService;

import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

@WebMvcTest({ProductController.class, ProductReviewController.class, OrderController.class})
class FilterControllerTest extends ControllerTestSupport {
    @MockitoBean ProductService products;
    @MockitoBean ReviewService reviews;
    @MockitoBean OrderService orders;
    @MockitoBean OrderCommandApplicationService commands;

    @Test
    void invalidAndDeferredProductParamsAreRejected() throws Exception {
        for (String query :
                List.of(
                        "keyword=x",
                        "categoryId=1",
                        "minRating=4.5",
                        "minRating=6",
                        "minPrice=-1",
                        "inStock=garbage",
                        "minPrice=10&maxPrice=1",
                        "size=101",
                        "minPrice=1&minPrice=2"))
            mvc.perform(get("/api/products?" + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(products);
    }

    @Test
    void validProductFiltersReachService() throws Exception {
        when(products.getProducts(any(), any()))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0, true, true));
        mvc.perform(get("/api/products?minRating=4&inStock=true&sort=price,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("totalElements").value(0));
        verify(products)
                .getProducts(
                        any(),
                        argThat(f -> f.getMinRating() == 4 && Boolean.TRUE.equals(f.getInStock())));
    }

    @Test
    void conflictingOrderFiltersAndCountParamsAreRejected() throws Exception {
        mvc.perform(get("/api/me/orders?tab=ALL&status=SHIPPED"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/me/orders/tab-counts?size=1")).andExpect(status().isBadRequest());
    }

    @Test
    void reviewStatsRejectFilters() throws Exception {
        mvc.perform(get("/api/products/1/reviews/statistics?rating=1"))
                .andExpect(status().isBadRequest());
    }
}
