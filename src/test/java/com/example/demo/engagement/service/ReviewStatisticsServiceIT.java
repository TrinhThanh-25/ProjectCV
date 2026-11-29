package com.example.demo.engagement.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.engagement.repository.RatingStatistics;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.order.enums.OrderStatus;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ReviewStatisticsServiceIT extends ServiceIntegrationSupport {

    private OrderFixtures orders;

    private ReviewFixtures reviews;

    @Autowired
    ReviewStatisticsService service;

    @BeforeEach
    void setUpFixtures() {
        orders = new OrderFixtures(entityManager, transactionManager);
        reviews = new ReviewFixtures(entityManager, transactionManager);
    }

    @Test
    void getShopStatistics_shouldReturnUsableStatisticsAfterServiceTransactionCloses() {
        OrderFixtures.Purchase purchase = orders.purchase(OrderStatus.COMPLETED);
        reviews.review(purchase, 4);
        Long shopId = purchase.catalog().shopId();

        Map<Long, RatingStatistics> result = service.getShopStatistics(List.of(shopId));

        assertThat(result).containsOnlyKeys(shopId);
        assertThat(result.get(shopId).getId()).isEqualTo(shopId);
        assertThat(result.get(shopId).getRating()).isEqualTo(4.0);
        assertThat(result.get(shopId).getCount()).isEqualTo(1L);
    }
}
