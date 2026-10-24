package com.example.demo.catalog.service;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.catalog.dto.response.ProductCardResponse;
import com.example.demo.config.ServiceIntegrationSupport;
import com.example.demo.fixture.catalog.ProductFixtures;
import com.example.demo.fixture.engagement.EngagementFixtures;
import com.example.demo.fixture.engagement.ReviewFixtures;
import com.example.demo.fixture.order.OrderFixtures;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.shop.dto.response.ShopSummaryResponse;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.service.ShopService;
import java.time.Instant;
import java.util.function.Function;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SummaryStatisticsServiceIT extends ServiceIntegrationSupport {
    @Autowired
    private ProductService productService;

    @Autowired
    private ShopService shopService;

    @Test
    void getProducts_shouldBatchStatisticsAndPreserveDefaults_whenProductCountIncreases() {
        ProductFixtures products = new ProductFixtures(entityManager, transactionManager);
        ProductFixtures.Catalog first = products.catalog();
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            productService.getProducts(pageable());
            long singleProductQueries = statistics.getPrepareStatementCount();
            ProductFixtures.Catalog second = products.catalog();
            OrderFixtures orders = new OrderFixtures(entityManager, transactionManager);
            ReviewFixtures reviews = new ReviewFixtures(entityManager, transactionManager);
            reviews.review(orders.purchase(first.ownerId(), first, OrderStatus.COMPLETED), 5);
            reviews.review(orders.purchase(second.ownerId(), first, OrderStatus.COMPLETED), 3);
            orders.purchase(second.ownerId(), second, OrderStatus.PENDING);

            statistics.clear();
            List<ProductCardResponse> cards = productService.getProducts(pageable()).content();
            long multipleProductQueries = statistics.getPrepareStatementCount();

            Map<Long, ProductCardResponse> byId = cards.stream()
                .collect(Collectors.toMap(ProductCardResponse::getId, Function.identity()));
            assertThat(cards).hasSize(2);
            assertThat(byId.get(first.productId()).getSoldCount()).isEqualTo(4L);
            assertThat(byId.get(first.productId()).getRating()).isEqualTo(4.0);
            assertThat(byId.get(first.productId()).getMinPrice()).isEqualByComparingTo("100");
            assertThat(byId.get(second.productId()).getSoldCount()).isZero();
            assertThat(byId.get(second.productId()).getRating()).isZero();
            assertThat(multipleProductQueries).isEqualTo(singleProductQueries);
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    @Test
    void getShopSummaries_shouldBatchStatisticsAndPreserveOrder_whenShopsHaveDifferentActivity() {
        ProductFixtures products = new ProductFixtures(entityManager, transactionManager);
        ProductFixtures.Catalog first = products.catalog();
        ProductFixtures.Catalog second = products.catalog();
        OrderFixtures orders = new OrderFixtures(entityManager, transactionManager);
        new ReviewFixtures(entityManager, transactionManager)
            .review(orders.purchase(second.ownerId(), first, OrderStatus.COMPLETED), 4);
        new EngagementFixtures(entityManager, transactionManager)
            .follow(second.ownerId(), first.shopId(), Instant.now());
        Shop firstShop = shopService.getShopEntity(first.shopId());
        Shop secondShop = shopService.getShopEntity(second.shopId());
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            shopService.getShopSummaries(List.of(firstShop));
            long singleShopQueries = statistics.getPrepareStatementCount();

            statistics.clear();
            List<ShopSummaryResponse> summaries = shopService.getShopSummaries(List.of(secondShop, firstShop));
            long multipleShopQueries = statistics.getPrepareStatementCount();

            assertThat(summaries).extracting(ShopSummaryResponse::getId)
                .containsExactly(second.shopId(), first.shopId());
            assertThat(summaries.getFirst().getFollowerCount()).isZero();
            assertThat(summaries.getFirst().getRating()).isZero();
            assertThat(summaries.getFirst().getRatingCount()).isZero();
            assertThat(summaries.getLast().getFollowerCount()).isEqualTo(1L);
            assertThat(summaries.getLast().getRating()).isEqualTo(4.0);
            assertThat(summaries.getLast().getRatingCount()).isEqualTo(1L);
            assertThat(summaries).extracting(ShopSummaryResponse::getProductCount).containsExactly(1L, 1L);
            assertThat(multipleShopQueries).isEqualTo(singleShopQueries);
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }
}
