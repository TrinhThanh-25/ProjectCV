package com.example.demo.engagement.controller;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.common.PaginationTestData.pageResponse;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.ControllerTestSupport;
import com.example.demo.engagement.dto.response.ReviewResponse;
import com.example.demo.engagement.service.ReviewService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(ProductReviewController.class)
class ProductReviewControllerTest extends ControllerTestSupport {

    @MockitoBean
    ReviewService reviewService;

    @Test
    void getProductReviews_shouldReturnOkWithRequestedProductReviews() throws Exception {
        ReviewResponse review = new ReviewResponse();
        review.setRating(5);
        when(reviewService.getReviewsForProduct(3L, pageable("createdAt"))).thenReturn(pageResponse(List.of(review)));
        mvc.perform(get("/api/products/3/reviews"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].rating").value(5));
    }

    @Test
    void getProductReviews_shouldReturnNotFound_whenProductDoesNotExist() throws Exception {
        when(reviewService.getReviewsForProduct(3L, pageable("createdAt"))).thenThrow(
            new ResourceNotFoundException("Product")
        );
        mvc.perform(get("/api/products/3/reviews"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Product"));
    }
}
