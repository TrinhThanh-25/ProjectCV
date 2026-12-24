package com.trinhthanh.marketplace.payment.internal.entity;

import com.trinhthanh.marketplace.payment.api.PaymentLineStatus;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shared.money.MoneyColumns;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * One Order's share of a Payment. It changes only through guarded UPDATEs (added with collect and void). The
 * {@code paid_at} column is mapped with its first writer.
 */
@Entity
@Table(name = "payment_lines")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class PaymentLine {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, updatable = false)
    private Payment payment;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "amount", column = @Column(name = "amount")),
        @AttributeOverride(name = "currency", column = @Column(name = "currency"))
    })
    private MoneyColumns amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentLineStatus status;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    static PaymentLine unpaid(Payment payment, UUID orderId, Money amount) {
        PaymentLine line = new PaymentLine();
        line.payment = payment;
        line.orderId = orderId;
        line.amount = MoneyColumns.of(amount);
        line.status = PaymentLineStatus.UNPAID;
        return line;
    }

    public Money getAmount() {
        return amount.toMoney();
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof PaymentLine that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return PaymentLine.class.hashCode();
    }
}
