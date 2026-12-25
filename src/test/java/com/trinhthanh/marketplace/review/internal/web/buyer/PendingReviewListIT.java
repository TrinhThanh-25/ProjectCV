package com.trinhthanh.marketplace.review.internal.web.buyer;

import static com.trinhthanh.marketplace.testsupport.ReviewSupport.pending;
import static com.trinhthanh.marketplace.testsupport.ReviewSupport.pendingJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.order.internal.service.OrderAutoCompletionJob;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.OrderSupport;
import com.trinhthanh.marketplace.testsupport.OrderSupport.Placed;
import com.trinhthanh.marketplace.testsupport.QueryCounter;
import com.trinhthanh.marketplace.testsupport.ReviewSupport;
import com.trinhthanh.marketplace.testsupport.TestClock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Pending reviews (reviews ticket 01, stories 1–7; NFR 1, 3, 5, 9). */
@IntegrationTest
@AutoConfigureMockMvc
class PendingReviewListIT {

    private static final Duration WINDOW = Duration.ofDays(30);

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final TestClock clock;
    private final OrderAutoCompletionJob job;

    PendingReviewListIT(MockMvc mvc, JdbcTemplate jdbc, TestClock clock, OrderAutoCompletionJob job) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.clock = clock;
        this.job = job;
    }

    /** A verified Buyer. Moving the clock expires its access token: sign in again with {@link #signIn}. */
    private Tokens buyer(String email) throws Exception {
        Tokens buyer = AuthSupport.register(mvc, email, true);
        db.markEmailVerified(email);
        return buyer;
    }

    private Tokens signIn(String email) throws Exception {
        return AuthSupport.loginMobile(mvc, email, AuthSupport.PASSWORD);
    }

    private Listed listed(int variants) throws Exception {
        Tokens seller = com.trinhthanh.marketplace.testsupport.SellerSupport.registerSellerWithShop(
                mvc, db, AuthSupport.newEmail());
        return CartSupport.withVariants(mvc, seller, images.confirmedJpeg(seller), variants);
    }

    /** Waits until the Buyer has this many Pending reviews, then returns the list. */
    private String awaitPending(Tokens buyer, String query, int count) {
        Awaitility.await()
                .atMost(Duration.ofSeconds(5))
                .untilAsserted(
                        () -> assertThat(JsonPath.<Integer>read(pendingJson(mvc, buyer, query), "$.content.length()"))
                                .isEqualTo(count));
        return rethrow(() -> pendingJson(mvc, buyer, query));
    }

    private static String rethrow(ThrowingSupplier supplier) {
        try {
            return supplier.get();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private interface ThrowingSupplier {
        String get() throws Exception;
    }

    @Test
    @DisplayName("Story 1: confirming receipt lists every Order item with all its fields")
    void confirmReceiptListsEveryOrderItem() throws Exception {
        Listed listed = listed(2);
        Placed placed = ReviewSupport.received(mvc, db, listed);
        String body = awaitPending(placed.buyer(), "", 2);

        List<String> itemIds = jdbc.query(
                "select id::text from order_items where order_id = ?", (rs, row) -> rs.getString(1), placed.order());
        assertThat(JsonPath.<List<String>>read(body, "$.content[*].orderItemId"))
                .containsExactlyInAnyOrderElementsOf(itemIds);
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.content[0]").keySet())
                .containsExactlyInAnyOrder(
                        "orderItemId",
                        "orderId",
                        "productId",
                        "productName",
                        "optionValues",
                        "image",
                        "completedAt",
                        "windowEndsAt");
        assertThat(JsonPath.<String>read(body, "$.content[0].orderId"))
                .isEqualTo(placed.order().toString());
        assertThat(JsonPath.<String>read(body, "$.content[0].productId"))
                .isEqualTo(listed.product().toString());
        assertThat(JsonPath.<String>read(body, "$.content[0].productName")).startsWith("Áo");
        assertThat(JsonPath.<List<String>>read(body, "$.content[*].optionValues[0]"))
                .containsExactlyInAnyOrder("S0", "S1");
        assertThat(JsonPath.<String>read(body, "$.content[0].image.urls.md")).isNotBlank();
        String completedAt = JsonPath.read(body, "$.content[0].completedAt");
        String windowEndsAt = JsonPath.read(body, "$.content[0].windowEndsAt");
        assertThat(java.time.Instant.parse(windowEndsAt))
                .isEqualTo(java.time.Instant.parse(completedAt).plus(WINDOW));
        assertThat(JsonPath.<Object>read(body, "$.nextCursor")).isNull();
    }

    @Test
    @DisplayName("Story 2: an Order completed by Auto-completion lists its Order items")
    void autoCompletionListsOrderItems() throws Exception {
        Listed listed = listed(2);
        CartSupport.setOnHand(mvc, listed, 0, 5);
        String email = AuthSupport.newEmail();
        Tokens buyer = buyer(email);
        for (UUID variant : listed.variants()) {
            CartSupport.addOk(mvc, buyer, variant, 1);
        }
        UUID order = OrderSupport.placeOne(mvc, buyer, OrderSupport.address(mvc, buyer));
        mvc.perform(OrderSupport.sellerConfirm(listed.seller(), order));
        mvc.perform(OrderSupport.sellerShip(listed.seller(), order, null));
        clock.advance(Duration.ofDays(7).plusMinutes(1));
        job.run();

        awaitPending(signIn(email), "", 2);
    }

    @Test
    @DisplayName("Story 3: a shipped Order and a cancelled Order list nothing")
    void shippedAndCancelledOrdersListNothing() throws Exception {
        Listed shippedListing = listed(1);
        Placed shipped = OrderSupport.shipped(mvc, db, shippedListing, 1);
        Placed cancelled = OrderSupport.placed(mvc, db, listed(1), 1);
        mvc.perform(OrderSupport.buyerCancel(cancelled.buyer(), cancelled.order(), null))
                .andExpect(status().isNoContent());
        // A completed Order of a third Buyer, so that the wait below proves events had time to be delivered.
        Placed done = ReviewSupport.received(mvc, db, listed(1));
        awaitPending(done.buyer(), "", 1);

        assertThat(JsonPath.<Integer>read(pendingJson(mvc, shipped.buyer(), ""), "$.content.length()"))
                .isZero();
        assertThat(JsonPath.<Integer>read(pendingJson(mvc, cancelled.buyer(), ""), "$.content.length()"))
                .isZero();
    }

    @Test
    @DisplayName("Story 4: soonest deadline first across pages, ending with a null cursor")
    void soonestDeadlineFirstAcrossPages() throws Exception {
        Tokens buyer = OrderSupport.verifiedBuyer(mvc, db);
        UUID first = completeOne(buyer);
        UUID second = completeOne(buyer);
        UUID third = completeOne(buyer);
        awaitPending(buyer, "", 3);

        String page1 = pendingJson(mvc, buyer, "size=2");
        assertThat(JsonPath.<List<String>>read(page1, "$.content[*].orderId"))
                .containsExactly(first.toString(), second.toString());
        String cursor = JsonPath.read(page1, "$.nextCursor");
        String page2 = pendingJson(mvc, buyer, "size=2&cursor=" + cursor);
        assertThat(JsonPath.<List<String>>read(page2, "$.content[*].orderId")).containsExactly(third.toString());
        assertThat(JsonPath.<Object>read(page2, "$.nextCursor")).isNull();
    }

    /** One Order of one Variant, completed a minute after the one before. Returns the Order's ID. */
    private UUID completeOne(Tokens buyer) throws Exception {
        clock.advance(Duration.ofMinutes(1));
        return ReviewSupport.received(mvc, buyer, listed(1)).order();
    }

    @Test
    @DisplayName("Story 4: a size above 100 is 400")
    void sizeAbove100Is400() throws Exception {
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        mvc.perform(pending(buyer, "size=101")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Story 4: a tampered cursor is 400")
    void tamperedCursorIs400() throws Exception {
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        mvc.perform(pending(buyer, "cursor=not-a-cursor")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Story 5 and NFR 5: listed 30 days minus a minute after completion, gone 30 days plus a minute after")
    void itemLeavesWhenWindowCloses() throws Exception {
        String email = AuthSupport.newEmail();
        Placed placed = ReviewSupport.received(mvc, buyer(email), listed(1));
        awaitPending(placed.buyer(), "", 1);

        clock.advance(WINDOW.minusMinutes(1));
        assertThat(JsonPath.<Integer>read(pendingJson(mvc, signIn(email), ""), "$.content.length()"))
                .isEqualTo(1);
        clock.advance(Duration.ofMinutes(2));
        assertThat(JsonPath.<Integer>read(pendingJson(mvc, signIn(email), ""), "$.content.length()"))
                .isZero();
    }

    @Test
    @DisplayName("Story 6 and NFR 1: another Buyer sees none of my Order items")
    void anotherBuyerSeesNone() throws Exception {
        Placed placed = ReviewSupport.received(mvc, db, listed(1));
        awaitPending(placed.buyer(), "", 1);
        Tokens other = AuthSupport.register(mvc, AuthSupport.newEmail(), true);

        assertThat(JsonPath.<Integer>read(pendingJson(mvc, other, ""), "$.content.length()"))
                .isZero();
    }

    @Test
    @DisplayName("Story 7: a new User gets 200, an empty list and a null cursor")
    void newUserGetsEmptyList() throws Exception {
        Tokens buyer = AuthSupport.register(mvc, AuthSupport.newEmail(), true);
        String body = pendingJson(mvc, buyer, "");
        assertThat(JsonPath.<Integer>read(body, "$.content.length()")).isZero();
        assertThat(JsonPath.<Object>read(body, "$.nextCursor")).isNull();
    }

    @Test
    @DisplayName("NFR 9: the list runs the same number of queries for one item as for five")
    void queryCountIsFixed() throws Exception {
        Placed one = ReviewSupport.received(mvc, db, listed(1));
        Placed many = ReviewSupport.received(mvc, db, listed(5));
        awaitPending(one.buyer(), "", 1);
        awaitPending(many.buyer(), "", 5);

        int forOne =
                QueryCounter.count(() -> mvc.perform(pending(one.buyer(), "")).andExpect(status().isOk()));
        int forMany =
                QueryCounter.count(() -> mvc.perform(pending(many.buyer(), "")).andExpect(status().isOk()));
        assertThat(forMany).isEqualTo(forOne);
    }
}
