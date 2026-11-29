package com.trinhthanh.marketplace.shared.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.math.BigDecimal;
import java.util.Currency;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MoneyTest {

    private static final Currency USD = Currency.getInstance("USD");

    @Test
    @DisplayName("Parses the API form into a VND amount with no fraction digits")
    void parsesApiForm() {
        // when
        Money money = Money.of("125000", "VND");

        // then
        assertThat(money).isEqualTo(Money.vnd(125_000));
        assertThat(money.amountAsString()).isEqualTo("125000");
    }

    @Test
    @DisplayName("Reads a numeric(19,2) value back as the same Money")
    void normalisesDatabaseScale() {
        // when
        Money money = new Money(new BigDecimal("125000.00"), Money.VND);

        // then
        assertThat(money).isEqualTo(Money.vnd(125_000));
        assertThat(money.amount().scale()).isZero();
    }

    @Test
    @DisplayName("Serialises large amounts without an exponent")
    void writesPlainString() {
        // when
        Money money = new Money(new BigDecimal("1E+6"), Money.VND);

        // then
        assertThat(money.amountAsString()).isEqualTo("1000000");
    }

    @Test
    @DisplayName("Keeps two fraction digits for a currency that has them")
    void keepsCurrencyScale() {
        // when
        Money money = Money.of("12.5", "USD");

        // then
        assertThat(money.amountAsString()).isEqualTo("12.50");
    }

    @Test
    @DisplayName("Rejects fraction digits the currency does not have instead of rounding")
    void rejectsLossyScale() {
        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> Money.of("10.5", "VND"));
    }

    @Test
    @DisplayName("Rejects an amount that does not fit numeric(19,2)")
    void rejectsOverflow() {
        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> Money.of("100000000000000000", "VND"));
        assertThat(Money.of("99999999999999999", "VND").amountAsString()).hasSize(17);
    }

    @ParameterizedTest(name = "amount \"{0}\"")
    @DisplayName("Rejects text that is not a decimal amount")
    @ValueSource(strings = {"", "abc", "1,5"})
    void rejectsGarbage(String amount) {
        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> Money.of(amount, "VND"));
    }

    @Test
    @DisplayName("Rejects an unknown currency code")
    void rejectsUnknownCurrency() {
        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> Money.of("1", "ZZZ"));
    }

    @Test
    @DisplayName("Rejects a currency without fraction digits such as XXX")
    void rejectsPseudoCurrency() {
        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> Money.of("1", "XXX"));
    }

    @Test
    @DisplayName("Adds, subtracts and multiplies in the same currency")
    void arithmetic() {
        // given
        Money a = Money.vnd(100_000);
        Money b = Money.vnd(25_000);

        // then
        assertThat(a.add(b)).isEqualTo(Money.vnd(125_000));
        assertThat(a.subtract(b)).isEqualTo(Money.vnd(75_000));
        assertThat(b.multiply(3)).isEqualTo(Money.vnd(75_000));
    }

    @Test
    @DisplayName("Refuses to combine or compare different currencies")
    void refusesCurrencyMismatch() {
        // given
        Money vnd = Money.vnd(1);
        Money usd = Money.zero(USD);

        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> vnd.add(usd));
        assertThatIllegalArgumentException().isThrownBy(() -> vnd.subtract(usd));
        assertThatIllegalArgumentException().isThrownBy(() -> vnd.compareTo(usd));
    }

    @Test
    @DisplayName("Reports zero and negative amounts, and orders by amount")
    void signAndOrder() {
        // then
        assertThat(Money.zero(Money.VND).isZero()).isTrue();
        assertThat(Money.vnd(1).isZero()).isFalse();
        assertThat(Money.vnd(-1).isNegative()).isTrue();
        assertThat(Money.vnd(1).isNegative()).isFalse();
        assertThat(Money.vnd(1)).isLessThan(Money.vnd(2));
    }
}
