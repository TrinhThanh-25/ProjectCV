package com.trinhthanh.marketplace.order.internal.entity;

import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shared.money.MoneyColumns;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * One Variant of an Order as it was at checkout (CONTEXT.md: Order item). The Variant, Product and Image IDs are plain
 * IDs with no foreign key: the copy outlives any change to them. Both amounts share one {@code currency} column.
 */
@Entity
@Table(name = "order_items")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class OrderItem {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private Order order;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "product_name", nullable = false, updatable = false)
    private String productName;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "option_values", nullable = false, updatable = false, columnDefinition = "text[]")
    private List<String> optionValues = new ArrayList<>();

    @Column(name = "image_id", updatable = false)
    private @Nullable UUID imageId;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "unit_price", nullable = false, updatable = false))
    @AttributeOverride(name = "currency", column = @Column(name = "currency", nullable = false, updatable = false))
    private MoneyColumns unitPrice;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "line_total", nullable = false, updatable = false))
    @AttributeOverride(
            name = "currency",
            column = @Column(name = "currency", nullable = false, insertable = false, updatable = false))
    private MoneyColumns lineTotal;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    static OrderItem copy(Order order, Order.ItemCopy copy) {
        OrderItem item = new OrderItem();
        item.order = order;
        item.variantId = copy.variantId();
        item.productId = copy.productId();
        item.productName = copy.productName();
        item.optionValues = new ArrayList<>(copy.optionValues());
        item.imageId = copy.imageId();
        item.unitPrice = MoneyColumns.of(copy.unitPrice());
        item.quantity = copy.quantity();
        item.lineTotal = MoneyColumns.of(copy.unitPrice().multiply(copy.quantity()));
        return item;
    }

    public List<String> getOptionValues() {
        return List.copyOf(optionValues);
    }

    public Money getUnitPrice() {
        return unitPrice.toMoney();
    }

    public Money getLineTotal() {
        return lineTotal.toMoney();
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof OrderItem that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return OrderItem.class.hashCode();
    }
}
