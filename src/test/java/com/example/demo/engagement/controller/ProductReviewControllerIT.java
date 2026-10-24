package com.example.demo.engagement.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.media.ImageUploadFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.order.enums.OrderStatus;
import org.junit.jupiter.api.Test;

class ProductReviewControllerIT extends ApiIntegrationSupport {

    @Test
    void getProductReviews_shouldReturnPersistedAuthorAndHistoricalProductSnapshot()
        throws Exception {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        reviews.review(purchase, 4);
        Long avatar = new ImageUploadFixtures(entityManager, transactionManager).image();
        jdbc.update(
            "UPDATE users SET profile_image_id=? WHERE id=?",
            avatar,
            purchase.userId()
        );

        mvc.perform(
            get("/api/products/{id}/reviews", purchase.catalog().productId()).cookie(
                accessToken(purchase.userId())
            )
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].rating").value(4))
            .andExpect(jsonPath("$.content[0].productName").value("Historical product"))
            .andExpect(
                jsonPath("$.content[0].author.profileImageId").value(avatar)
            );
    }

    @Test
    void getProductReviews_shouldReturnEmptyList_whenProductHasNoReviews() throws Exception {
        ProductFixtures.Catalog catalog = products.catalog();

        mvc.perform(
            get("/api/products/{id}/reviews", catalog.productId()).cookie(
                accessToken(catalog.ownerId())
            )
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(0));
    }
}
