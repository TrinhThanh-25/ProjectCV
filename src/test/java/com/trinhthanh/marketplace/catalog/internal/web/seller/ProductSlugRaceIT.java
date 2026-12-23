package com.trinhthanh.marketplace.catalog.internal.web.seller;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Two Products of one name created at once (storefront-browse, ticket 01): both are created, with distinct Slugs. */
@IntegrationTest
@AutoConfigureMockMvc
class ProductSlugRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final JdbcTemplate jdbc;

    ProductSlugRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("Two Sellers creating a Product of one name at once both get 201 and distinct Slugs")
    void sameNameRaced() throws Exception {
        // given: two racers, so the one retry the create allows is always enough
        String name = "q" + UUID.randomUUID().toString().replace("-", "");
        List<Callable<Integer>> attempts = List.of(create(name), create(name));

        // when
        List<Integer> statuses = RaceSupport.raceAll(attempts);

        // then
        assertThat(statuses).containsExactly(201, 201);
        assertThat(jdbc.queryForList("select slug from products where slug like ?", String.class, name + "%"))
                .containsExactlyInAnyOrder(name, name + "-2");
    }

    private Callable<Integer> create(String name) throws Exception {
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, AuthSupport.newEmail());
        return () -> {
            try {
                return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                        "/api/v1/seller/products")
                                .header("Authorization", seller.bearer())
                                .contentType("application/json")
                                .content("""
                                        {"name":"%s","categoryId":"%s"}""".formatted(
                                                name, com.trinhthanh.marketplace.testsupport.SeededCategories.LEAF)))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            } catch (Exception e) {
                return 500;
            }
        };
    }
}
