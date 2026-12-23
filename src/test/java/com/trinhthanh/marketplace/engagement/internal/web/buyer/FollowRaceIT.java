package com.trinhthanh.marketplace.engagement.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.FollowSupport.follow;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.followOk;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.shopId;
import static com.trinhthanh.marketplace.testsupport.FollowSupport.unfollow;
import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.engagement.event.FollowChangedEvent;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.Snapshots;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

/** Parallel follows and unfollows of one Shop (ticket 03, NFR 7; contended write: the row's status guard). */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class FollowRaceIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;

    FollowRaceIT(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
    }

    private int status(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        return mvc.perform(request).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("NFR 7: parallel follows all answer 204, leave one FOLLOWING row at version 0 and publish one event")
    void parallelFollowsPublishOneEvent(ApplicationEvents events) throws Exception {
        UUID shop = shopId(mvc, CartSupport.listed(mvc, db, images).seller());
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        List<Integer> statuses = RaceSupport.raceAll(8, () -> status(follow(buyer, shop)));
        assertThat(statuses).containsOnly(204);
        assertThat(jdbc.queryForObject(
                        "select count(*) || ':' || max(status) || ':' || max(version) from shop_follows where shop_id = ?",
                        String.class,
                        shop))
                .isEqualTo("1:FOLLOWING:0");
        assertThat(events.stream(FollowChangedEvent.class)).hasSize(1);
    }

    @Test
    @DisplayName("NFR 7: racing follows and unfollows leave a Follower count that matches the row's final status")
    void racingFollowAndUnfollowCountMatchesFinalStatus(ApplicationEvents events) throws Exception {
        UUID shop = shopId(mvc, CartSupport.listed(mvc, db, images).seller());
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        followOk(mvc, buyer, shop);
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            tasks.add(() -> status(unfollow(buyer, shop)));
            tasks.add(() -> status(follow(buyer, shop)));
        }
        assertThat(RaceSupport.raceAll(tasks)).containsOnly(204);
        // The first insert is version 0 and every flip adds 1, so the status and version must agree on parity.
        String row = Objects.requireNonNull(jdbc.queryForObject(
                "select count(*) || ':' || max(status) || ':' || max(version) from shop_follows where shop_id = ?",
                String.class,
                shop));
        assertThat(row).matches("1:(FOLLOWING:[02468]|UNFOLLOWED:[13579])");
        // One event per real change: the first follow (version 0) and each flip the version counts.
        int changes = Integer.parseInt(row.substring(row.lastIndexOf(':') + 1)) + 1;
        assertThat(events.stream(FollowChangedEvent.class)).hasSize(changes);
        Snapshots.awaitHandled(jdbc);
        assertThat(jdbc.queryForObject(
                        "select count(*) from storefront_shop_follows where shop_id = ? and following",
                        Long.class,
                        shop))
                .isEqualTo(row.contains("FOLLOWING") ? 1L : 0L);
    }
}
