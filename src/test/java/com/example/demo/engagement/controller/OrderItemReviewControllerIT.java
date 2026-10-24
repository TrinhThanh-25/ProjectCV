package com.example.demo.engagement.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.config.ApiIntegrationSupport;
import com.example.demo.engagement.dto.request.ReviewRequest;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.media.ImageUploadFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.user.enums.PermissionName;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

class OrderItemReviewControllerIT extends ApiIntegrationSupport {

    @Test
    void createReview_shouldCommitOwnedReviewAndImageCollection() throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.COMPLETED);
        ReviewRequest request = request(5, purchase.userId());

        mvc.perform(
            withCsrf(post(path(purchase)))
                .cookie(accessToken(purchase.userId()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.rating").value(5))
            .andExpect(jsonPath("$.imageIds[0]").value(request.getImageIds().getFirst()));

        assertThat(
            jdbc.queryForObject(
                "SELECT user_id FROM reviews WHERE order_item_id=?",
                Long.class,
                purchase.itemId()
            )
        ).isEqualTo(purchase.userId());
        assertThat(
            jdbc.queryForObject("SELECT COUNT(*) FROM review_images", Integer.class)
        ).isEqualTo(1);
    }

    @Test
    void createReview_shouldReturnNotFoundWithoutPersisting_whenImageDoesNotExist() throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.COMPLETED);
        ReviewRequest request = request(5, purchase.userId());
        request.setImageIds(List.of(Long.MAX_VALUE));

        mvc.perform(withCsrf(post(path(purchase)))
                .cookie(accessToken(purchase.userId()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reviews", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM review_images", Integer.class)).isZero();
    }

    @Test
    void createReview_shouldReturnConflict_whenItemAlreadyReviewed() throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.COMPLETED);
        reviews.review(purchase, 3);

        mvc.perform(
            withCsrf(post(path(purchase)))
                .cookie(accessToken(purchase.userId()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request(5, purchase.userId())))
        ).andExpect(status().isConflict());

        assertThat(jdbc.queryForObject("SELECT rating FROM reviews", Integer.class)).isEqualTo(3);
    }

    @Test
    void createReview_shouldRejectPendingOrderWithoutWritingReview() throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.PENDING);

        mvc.perform(
            withCsrf(post(path(purchase)))
                .cookie(accessToken(purchase.userId()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request(5, purchase.userId())))
        ).andExpect(status().isConflict());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reviews", Integer.class)).isZero();
    }

    @ParameterizedTest(name = "rating={0}")
    @ValueSource(ints = { 0, 6 })
    void createReview_shouldRejectInvalidRatingBeforePersisting(int rating) throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.COMPLETED);

        mvc.perform(
            withCsrf(post(path(purchase)))
                .cookie(accessToken(purchase.userId()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request(rating, purchase.userId())))
        ).andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reviews", Integer.class)).isZero();
    }

    @Test
    void updateReview_shouldCommitNewRatingAndComment() throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.COMPLETED);
        Long review = reviews.review(purchase, 3);

        mvc.perform(
            withCsrf(put(path(purchase)))
                .cookie(accessToken(purchase.userId()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request(5, purchase.userId())))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(review))
            .andExpect(jsonPath("$.rating").value(5));

        assertThat(
            jdbc.queryForObject("SELECT comment FROM reviews WHERE id=?", String.class, review)
        ).isEqualTo("Updated review");
    }

    @Test
    void updateReview_shouldReturnNotFoundAndPreserveReview_whenCallerIsNotOwner()
        throws Exception {
        OrderFixtures.Purchase purchase = purchase(OrderStatus.COMPLETED);
        Long review = reviews.review(purchase, 3);
        Long other = identities.user(PermissionName.REVIEW_MANAGE);

        mvc.perform(
            withCsrf(put(path(purchase)))
                .cookie(accessToken(other))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request(5, purchase.userId())))
        ).andExpect(status().isNotFound());

        assertThat(
            jdbc.queryForObject("SELECT rating FROM reviews WHERE id=?", Integer.class, review)
        ).isEqualTo(3);
    }

    private OrderFixtures.Purchase purchase(OrderStatus status) {
        ProductFixtures.Catalog catalog = products.catalog();
        Long user = identities.user(PermissionName.REVIEW_MANAGE);
        return orders.purchase(user, catalog, status);
    }

    private String path(OrderFixtures.Purchase purchase) {
        return "/api/me/orders/" + purchase.orderId() + "/items/" + purchase.itemId() + "/review";
    }

    private ReviewRequest request(int rating, Long userId) {
        ReviewRequest request = new ReviewRequest();
        request.setRating(rating);
        request.setComment("Updated review");
        request.setImageIds(List.of(new ImageUploadFixtures(entityManager, transactionManager).image(userId)));
        return request;
    }
}
