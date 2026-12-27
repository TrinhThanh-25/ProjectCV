package com.trinhthanh.marketplace.shared.money;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.util.Currency;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * How {@link Money} is stored: {@code numeric(19,2)} plus {@code char(3)} (persistence.md). An entity embeds it with
 * {@code @AttributeOverrides} to name its columns, and converts with {@link #of} and {@link #toMoney}.
 */
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@SuppressWarnings("NullAway.Init") // JPA fills the fields after the protected constructor, where NullAway cannot see
public class MoneyColumns {

    @Column(name = "amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    public static MoneyColumns of(Money money) {
        MoneyColumns columns = new MoneyColumns();
        columns.amount = money.amount();
        columns.currency = money.currency().getCurrencyCode();
        return columns;
    }

    public Money toMoney() {
        return new Money(amount, Currency.getInstance(currency));
    }
}
