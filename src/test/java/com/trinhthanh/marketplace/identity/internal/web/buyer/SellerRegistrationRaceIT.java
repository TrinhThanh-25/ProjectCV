package com.trinhthanh.marketplace.identity.internal.web.buyer;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Concurrent seller registrations by one User (seller-shop, ticket 02). */
@IntegrationTest
@AutoConfigureMockMvc
class SellerRegistrationRaceIT {

    private final MockMvc mvc;
    private final IdentityDb db;

    SellerRegistrationRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.db = new IdentityDb(jdbc);
    }

    @Test
    @DisplayName("Concurrent registrations all return 200 and leave one SELLER row")
    void concurrentRegistrationsLeaveOneRole() throws Exception {
        // given
        String email = AuthSupport.newEmail();
        Tokens tokens = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);

        // when
        List<Integer> statuses = RaceSupport.raceAll(
                6,
                () -> mvc.perform(SellerSupport.registrationRequest(tokens, true))
                        .andReturn()
                        .getResponse()
                        .getStatus());

        // then
        assertThat(statuses).containsOnly(200);
        assertThat(db.roles(email)).containsExactly("BUYER", "SELLER");
    }
}
