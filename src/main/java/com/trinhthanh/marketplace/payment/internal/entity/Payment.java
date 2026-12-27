package com.trinhthanh.marketplace.payment.internal.entity;

import com.trinhthanh.marketplace.payment.api.PaymentMethod;
import com.trinhthanh.marketplace.shared.money.Money;
import com.trinhthanh.marketplace.shared.money.MoneyColumns;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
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
 * The Payment of one Checkout (CONTEXT.md: Payment), with one line per Order. {@code checkoutId} is a plain ID:
 * {@code payment} cannot see {@code order}. The {@code status} and {@code expires_at} columns are MoMo's and stay
 * null for COD, so they are not mapped until {@code momo-payment}.
 */
@Entity
@Table(name = "payments")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class Payment {

    @Id
    @GeneratedValue
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "checkout_id", nullable = false, updatable = false)
    private UUID checkoutId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private PaymentMethod method;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "amount", column = @Column(name = "amount")),
        @AttributeOverride(name = "currency", column = @Column(name = "currency"))
    })
    private MoneyColumns amount;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PaymentLine> lines = new ArrayList<>();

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

    private Payment(UUID checkoutId, PaymentMethod method) {
        this.checkoutId = checkoutId;
        this.method = method;
    }

    /**
     * A Payment with an {@code UNPAID} line per entry of {@code lines} (Order ID to payable). Its amount is their sum.
     */
    public static Payment of(UUID checkoutId, PaymentMethod method, List<Line> lines) {
        Payment payment = new Payment(checkoutId, method);
        Money total = Money.zero(Money.VND);
        for (Line line : lines) {
            payment.lines.add(PaymentLine.unpaid(payment, line.orderId(), line.amount()));
            total = total.add(line.amount());
        }
        payment.amount = MoneyColumns.of(total);
        return payment;
    }

    /** One Order's share, as {@link #of} takes it. */
    public record Line(UUID orderId, Money amount) {}

    public Money getAmount() {
        return amount.toMoney();
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Payment that && id != null && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return Payment.class.hashCode();
    }
}
