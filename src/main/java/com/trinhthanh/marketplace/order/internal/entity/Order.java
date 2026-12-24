package com.trinhthanh.marketplace.order.internal.entity;

import com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shared.money.MoneyColumns;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * One Shop's part of a Checkout (CONTEXT.md: Order), with copies of the Address and of each item as they were at
 * checkout. The three amounts share one {@code currency} column, so only the merchandise total writes it. The step
 * times, the Cancellation and the Shipping columns are mapped with the transitions that write them.
 */
@Entity
@Table(name = "orders")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Order {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "checkout_id", nullable = false, updatable = false)
    private UUID checkoutId;

    @Column(name = "shop_id", nullable = false, updatable = false)
    private UUID shopId;

    @Column(name = "buyer_id", nullable = false, updatable = false)
    private UUID buyerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "merchandise_total", nullable = false))
    @AttributeOverride(name = "currency", column = @Column(name = "currency", nullable = false))
    private MoneyColumns merchandiseTotal;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "shipping_fee", nullable = false))
    @AttributeOverride(
            name = "currency",
            column = @Column(name = "currency", nullable = false, insertable = false, updatable = false))
    private MoneyColumns shippingFee;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "payable_total", nullable = false))
    @AttributeOverride(
            name = "currency",
            column = @Column(name = "currency", nullable = false, insertable = false, updatable = false))
    private MoneyColumns payableTotal;

    /** Personal data copied from the Address: never logged. */
    @Column(name = "recipient_name", nullable = false, updatable = false)
    private String recipientName;

    @Column(name = "recipient_phone", nullable = false, updatable = false)
    private String recipientPhone;

    @Column(name = "address_line", nullable = false, updatable = false)
    private String addressLine;

    @Column(name = "placed_at", nullable = false, updatable = false)
    private Instant placedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private @Nullable UUID createdBy;

    @LastModifiedBy
    @Column(name = "updated_by")
    private @Nullable UUID updatedBy;

    @Version
    private long version;

    /** What an Order copies from the Address. Personal data: never logged. */
    public record Recipient(String name, String phone, String line) {

        @Override
        public String toString() {
            return "Recipient[redacted]";
        }
    }

    /** What an Order item copies from its Variant and Cart item. */
    public record ItemCopy(
            UUID variantId,
            UUID productId,
            String productName,
            List<String> optionValues,
            @Nullable UUID imageId,
            Money unitPrice,
            int quantity) {

        public ItemCopy {
            optionValues = List.copyOf(optionValues);
        }
    }

    /**
     * A COD Order awaiting Order confirmation, with its items. Its merchandise total is the sum of the lines, and its
     * payable adds the shipping fee.
     */
    public static Order placeCod(
            UUID checkoutId,
            UUID shopId,
            UUID buyerId,
            Recipient recipient,
            List<ItemCopy> items,
            Money shippingFee,
            Instant placedAt) {
        Order order = new Order();
        order.checkoutId = checkoutId;
        order.shopId = shopId;
        order.buyerId = buyerId;
        order.status = OrderStatus.AWAITING_CONFIRMATION;
        order.recipientName = recipient.name();
        order.recipientPhone = recipient.phone();
        order.addressLine = recipient.line();
        order.placedAt = placedAt;
        Money merchandise = Money.zero(shippingFee.currency());
        for (ItemCopy item : items) {
            OrderItem orderItem = OrderItem.copy(order, item);
            order.items.add(orderItem);
            merchandise = merchandise.add(orderItem.getLineTotal());
        }
        order.merchandiseTotal = MoneyColumns.of(merchandise);
        order.shippingFee = MoneyColumns.of(shippingFee);
        order.payableTotal = MoneyColumns.of(merchandise.add(shippingFee));
        return order;
    }

    public Money getMerchandiseTotal() {
        return merchandiseTotal.toMoney();
    }

    public Money getShippingFee() {
        return shippingFee.toMoney();
    }

    public Money getPayableTotal() {
        return payableTotal.toMoney();
    }

    public Recipient getRecipient() {
        return new Recipient(recipientName, recipientPhone, addressLine);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Order that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Order.class.hashCode();
    }
}
