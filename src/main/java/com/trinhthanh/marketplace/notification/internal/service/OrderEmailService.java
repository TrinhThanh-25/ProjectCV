package com.trinhthanh.marketplace.notification.internal.service;

import com.trinhthanh.marketplace.notification.internal.entity.Recipient;
import com.trinhthanh.marketplace.notification.internal.integration.OutgoingMail;
import com.trinhthanh.marketplace.notification.internal.integration.SmtpMailSender;
import com.trinhthanh.marketplace.notification.internal.repository.RecipientRepository;
import com.trinhthanh.marketplace.order.event.OrderCancelledEvent;
import com.trinhthanh.marketplace.order.event.OrderPlacedEvent;
import com.trinhthanh.marketplace.order.event.OrderShippedEvent;
import com.trinhthanh.marketplace.shared.money.Money;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/**
 * Sends the Order emails: placed (Buyer), new order (Shop owner), shipped (Buyer) and cancelled (the side that did not
 * cancel). The recipient comes from the Recipient directory by User ID. Delivery is at least once, so a redelivered
 * event sends the email again and stores nothing (ADR-0026). A User with no directory entry yet throws, so the
 * publication stays incomplete and is tried again. No address, note or other event field is logged.
 */
@Slf4j
@Service
public class OrderEmailService {

    private static final Locale VIETNAMESE = Locale.forLanguageTag("vi-VN");
    private static final String NONE = "Chưa cập nhật";

    private final RecipientRepository recipients;
    private final SmtpMailSender sender;
    private final MailTemplates templates;

    OrderEmailService(RecipientRepository recipients, SmtpMailSender sender, MailTemplates templates) {
        this.recipients = recipients;
        this.sender = sender;
        this.templates = templates;
    }

    @ApplicationModuleListener
    void on(OrderPlacedEvent event) {
        String total = format(event.payable());
        send(
                event.buyerId(),
                "order-placed",
                "Đơn hàng của bạn đã được đặt",
                Map.of("orderId", event.orderId(), "shopName", event.shopName(), "total", total));
        send(
                event.shopOwnerId(),
                "order-new",
                "Bạn có đơn hàng mới",
                Map.of("orderId", event.orderId(), "shopName", event.shopName(), "total", total));
        log.info("Order placed emails sent");
    }

    @ApplicationModuleListener
    void on(OrderShippedEvent event) {
        send(
                event.buyerId(),
                "order-shipped",
                "Đơn hàng của bạn đang được giao",
                Map.of(
                        "orderId", event.orderId(),
                        "shopName", event.shopName(),
                        "carrier", orNone(event.carrierName()),
                        "tracking", orNone(event.trackingNumber())));
        log.info("Order shipped email sent");
    }

    @ApplicationModuleListener
    void on(OrderCancelledEvent event) {
        boolean byBuyer = "BUYER".equals(event.cancelledBy());
        send(
                byBuyer ? event.shopOwnerId() : event.buyerId(),
                "order-cancelled",
                "Đơn hàng đã bị hủy",
                Map.of(
                        "orderId", event.orderId(),
                        "shopName", event.shopName(),
                        "actor", byBuyer ? "Người mua" : "Người bán",
                        "reason", reasonText(event.reason())));
        log.info("Order cancelled email sent");
    }

    private void send(UUID userId, String template, String subject, Map<String, Object> variables) {
        Recipient to =
                recipients.findById(userId).orElseThrow(() -> new IllegalStateException("No Recipient entry yet"));
        MailTemplates.Rendered body = templates.render(template, variables);
        sender.send(new OutgoingMail(to.getEmail(), subject, body.text(), body.html()));
    }

    private static String format(Money money) {
        NumberFormat format = NumberFormat.getCurrencyInstance(VIETNAMESE);
        format.setCurrency(money.currency());
        return format.format(money.amount());
    }

    private static String orNone(@Nullable String value) {
        return value == null || value.isBlank() ? NONE : value;
    }

    private static String reasonText(@Nullable String reason) {
        if (reason == null) {
            return "Không nêu lý do";
        }
        return switch (reason) {
            case "CHANGED_MIND" -> "Đổi ý";
            case "ORDERED_BY_MISTAKE" -> "Đặt nhầm";
            case "FOUND_CHEAPER" -> "Tìm được giá rẻ hơn";
            case "OUT_OF_STOCK" -> "Hết hàng";
            case "CANNOT_SHIP_TO_ADDRESS" -> "Không giao được đến địa chỉ này";
            case "BUYER_REQUEST" -> "Theo yêu cầu của người mua";
            default -> "Lý do khác";
        };
    }
}
