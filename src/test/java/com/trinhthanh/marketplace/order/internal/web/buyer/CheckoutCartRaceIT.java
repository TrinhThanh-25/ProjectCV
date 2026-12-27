package com.trinhthanh.marketplace.order.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.CartSupport.addOk;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

/** Parallel checkouts of one Cart (ticket 01, NFR 8; contended write: the User row lock that {@code CartApi} takes). */
@IntegrationTest
@AutoConfigureMockMvc
class CheckoutCartRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    CheckoutCartRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    @Test
    @DisplayName("Parallel checkouts of one Cart create its Orders once; the others find nothing selected")
    void twoCheckoutsOfOneCartCreateOrdersOnce() throws Exception {
        // given
        Listed listed = CartSupport.listed(mvc, db, images);
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        addOk(mvc, buyer, listed.variant(), 1);
        UUID address = OrderSupport.address(mvc, buyer);

        // when
        List<MockHttpServletResponse> responses = RaceSupport.raceAll(
                4,
                () -> mvc.perform(OrderSupport.checkout(buyer, address))
                        .andReturn()
                        .getResponse());

        // then
        assertThat(responses.stream().filter(response -> response.getStatus() == 201))
                .hasSize(1);
        for (MockHttpServletResponse response : responses) {
            if (response.getStatus() != 201) {
                assertThat(response.getStatus()).isEqualTo(422);
                assertThat(response.getContentAsString()).contains("ORDER_NO_SELECTED_ITEMS");
            }
        }
        assertThat(IdentityDb.count(jdbc, "select count(*) from checkouts")).isEqualTo(1);
        assertThat(IdentityDb.count(jdbc, "select count(*) from orders")).isEqualTo(1);
        assertThat(IdentityDb.count(
                        jdbc,
                        "select reserved from stocks where variant_id = ?::uuid",
                        listed.variant().toString()))
                .isEqualTo(1);
    }
}
