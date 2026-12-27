package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import java.time.Duration;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** The public Product page follows the Reservations a checkout makes (ticket 02, NFR 10). */
@IntegrationTest
@AutoConfigureMockMvc
class CheckoutStockProjectionIT {

    private final MockMvc mvc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CheckoutStockProjectionIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private void awaitAvailable(String slug, int available) {
        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            String body = mvc.perform(get("/api/v1/products/" + slug))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            assertThat(JsonPath.<Integer>read(body, "$.variants[0].available")).isEqualTo(available);
        });
    }

    @Test
    @DisplayName("NFR 10: after a checkout of 2 of 3 units, the Product page shows 1 available")
    void productPageFollowsReservation() throws Exception {
        // given a published Product with 3 units on the Product page
        Listed listed = CartSupport.listed(mvc, db, images);
        String slug = JsonPath.read(
                mvc.perform(get("/api/v1/seller/products/" + listed.product())
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        listed.seller().bearer()))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.slug");
        awaitAvailable(slug, 3);

        // when a Buyer checks out 2 of them
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 2);
        OrderSupport.checkoutOk(mvc, buyer, OrderSupport.address(mvc, buyer));

        // then
        awaitAvailable(slug, 1);
    }
}
