package com.trinhthanh.marketplace.order.internal.email;

import static com.trinhthanh.marketplace.testsupport.OrderSupport.address;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.buyerCancel;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.placeOne;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerCancel;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerConfirm;
import static com.trinhthanh.marketplace.testsupport.OrderSupport.sellerShip;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trinhthanh.marketplace.order.event.OrderShippedEvent;
import com.trinhthanh.marketplace.testsupport.AuthSupport;
import com.trinhthanh.marketplace.testsupport.AuthSupport.Tokens;
import com.trinhthanh.marketplace.testsupport.CapturedMail;
import com.trinhthanh.marketplace.testsupport.CartSupport;
import com.trinhthanh.marketplace.testsupport.CartSupport.Listed;
import com.trinhthanh.marketplace.testsupport.ConfirmedImages;
import com.trinhthanh.marketplace.testsupport.IdentityDb;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import com.trinhthanh.marketplace.testsupport.RecordingMailSender;
import com.trinhthanh.marketplace.testsupport.SellerSupport;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/** The Order emails (order-lifecycle ticket 09, stories 32–35). */
@IntegrationTest
@AutoConfigureMockMvc
class OrderEmailIT {

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final IdentityDb db;
    private final ConfirmedImages images;
    private final RecordingMailSender mail;
    private final ApplicationEventPublisher publisher;
    private final TransactionTemplate tx;

    OrderEmailIT(
            MockMvc mvc,
            JdbcTemplate jdbc,
            RecordingMailSender mail,
            ApplicationEventPublisher publisher,
            TransactionTemplate tx) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.db = new IdentityDb(jdbc);
        this.images = new ConfirmedImages(mvc);
        this.mail = mail;
        this.publisher = publisher;
        this.tx = tx;
    }

    /** A Seller (with their email), a Buyer (with theirs) and the Buyer's COD Order. */
    private record Scene(String sellerEmail, Tokens seller, String buyerEmail, Tokens buyer, UUID order) {}

    private Scene scene() throws Exception {
        String sellerEmail = AuthSupport.newEmail();
        Tokens seller = SellerSupport.registerSellerWithShop(mvc, db, sellerEmail);
        Listed listed = CartSupport.listedOf(mvc, seller, images);
        String buyerEmail = AuthSupport.newEmail();
        Tokens buyer = AuthSupport.register(mvc, buyerEmail, true);
        db.markEmailVerified(buyerEmail);
        CartSupport.addOk(mvc, buyer, listed.variant(), 1);
        UUID order = placeOne(mvc, buyer, address(mvc, buyer));
        return new Scene(sellerEmail, seller, buyerEmail, buyer, order);
    }

    private static boolean about(CapturedMail mail, UUID order) {
        return mail.text() != null && mail.text().contains(order.toString());
    }

    @Test
    @DisplayName("Story 32: the Buyer gets an order-placed email with the Order and its total")
    void buyerGetsOrderPlaced() throws Exception {
        Scene s = scene();

        CapturedMail received = mail.awaitTo(s.buyerEmail(), m -> about(m, s.order()));

        assertThat(received.subject()).isEqualTo("Đơn hàng của bạn đã được đặt");
        assertThat(received.text()).contains("130.000");
        assertThat(received.html()).contains(s.order().toString());
    }

    @Test
    @DisplayName("Story 33: the Shop owner gets a new-order email, with no address, phone or note")
    void shopOwnerGetsNewOrder() throws Exception {
        Scene s = scene();

        CapturedMail received = mail.awaitTo(s.sellerEmail(), m -> about(m, s.order()));

        assertThat(received.subject()).isEqualTo("Bạn có đơn hàng mới");
        assertThat(received.text()).doesNotContain("Le Loi").doesNotContain("0901234567");
    }

    @Test
    @DisplayName("Story 34: shipping emails the Buyer the carrier and the tracking number")
    void buyerGetsShippedWithTracking() throws Exception {
        Scene s = scene();
        mvc.perform(sellerConfirm(s.seller(), s.order())).andExpect(status().isNoContent());
        mvc.perform(sellerShip(s.seller(), s.order(), """
                        {"carrierName":"GHN","trackingNumber":"TRK-9"}""")).andExpect(status().isNoContent());

        CapturedMail received =
                mail.awaitTo(s.buyerEmail(), m -> "Đơn hàng của bạn đang được giao".equals(m.subject()));

        assertThat(received.text())
                .contains(s.order().toString())
                .contains("GHN")
                .contains("TRK-9");
    }

    @Test
    @DisplayName("Story 35: a Seller's cancel emails the Buyer with the reason")
    void sellerCancelEmailsBuyer() throws Exception {
        Scene s = scene();
        mvc.perform(sellerCancel(s.seller(), s.order(), """
                        {"reason":"OUT_OF_STOCK","note":"secret note"}""")).andExpect(status().isNoContent());

        CapturedMail received = mail.awaitTo(s.buyerEmail(), m -> "Đơn hàng đã bị hủy".equals(m.subject()));

        assertThat(received.text()).contains("Người bán").contains("Hết hàng").doesNotContain("secret note");
        assertThat(mail.sentTo(s.sellerEmail()).stream().filter(m -> "Đơn hàng đã bị hủy".equals(m.subject())))
                .isEmpty();
    }

    @Test
    @DisplayName("Story 35: a Buyer's cancel emails the Shop owner with the reason")
    void buyerCancelEmailsShopOwner() throws Exception {
        Scene s = scene();
        mvc.perform(buyerCancel(s.buyer(), s.order(), """
                        {"reason":"CHANGED_MIND","note":"secret note"}""")).andExpect(status().isNoContent());

        CapturedMail received = mail.awaitTo(s.sellerEmail(), m -> "Đơn hàng đã bị hủy".equals(m.subject()));

        assertThat(received.text()).contains("Người mua").contains("Đổi ý").doesNotContain("secret note");
    }

    @Test
    @DisplayName("Required test, event listener: a redelivered event sends the email again and stores nothing")
    void redeliverySendsAgainAndStoresNothing() throws Exception {
        Scene s = scene();
        UUID buyerId = UUID.fromString(db.userId(s.buyerEmail()));
        OrderShippedEvent event = new OrderShippedEvent(s.order(), buyerId, "Shop", "GHN", "TRK-1");
        int recipients = IdentityDb.count(jdbc, "select count(*) from recipients");

        tx.executeWithoutResult(status -> publisher.publishEvent(event));
        tx.executeWithoutResult(status -> publisher.publishEvent(event));

        org.awaitility.Awaitility.await()
                .atMost(java.time.Duration.ofSeconds(10))
                .until(() -> mail.sentTo(s.buyerEmail()).stream()
                                .filter(m -> "Đơn hàng của bạn đang được giao".equals(m.subject()))
                                .count()
                        == 2);
        assertThat(IdentityDb.count(jdbc, "select count(*) from recipients")).isEqualTo(recipients);
    }
}
