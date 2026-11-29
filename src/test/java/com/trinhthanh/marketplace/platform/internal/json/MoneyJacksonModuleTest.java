package com.trinhthanh.marketplace.platform.internal.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.shared.money.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Pins the JSON contract of api.md#payloads: {@code { "amount": "125000", "currency": "VND" }}. */
class MoneyJacksonModuleTest {

    record Price(Money price, String label) {}

    private final JsonMapper mapper =
            JsonMapper.builder().addModule(new MoneyJacksonModule()).build();

    @Test
    @DisplayName("Money is written as an object with a decimal string amount and the currency code")
    void serialisesTheContract() {
        // when
        String json = mapper.writeValueAsString(Money.vnd(125000));

        // then
        assertThat(json).isEqualTo("{\"amount\":\"125000\",\"currency\":\"VND\"}");
    }

    @Test
    @DisplayName("The amount keeps no exponent and no trailing zeros beyond the currency's fraction digits")
    void amountIsAPlainString() {
        // when
        String json = mapper.writeValueAsString(Money.of("1E+3", "VND"));

        // then
        assertThat(json).isEqualTo("{\"amount\":\"1000\",\"currency\":\"VND\"}");
    }

    @Test
    @DisplayName("Money is read from the contract form, in either property order")
    void deserialisesTheContract() {
        // when / then
        assertThat(mapper.readValue("{ \"amount\": \"125000\", \"currency\": \"VND\" }", Money.class))
                .isEqualTo(Money.vnd(125000));
        assertThat(mapper.readValue("{\"currency\":\"VND\",\"amount\":\"125000\"}", Money.class))
                .isEqualTo(Money.vnd(125000));
    }

    @Test
    @DisplayName("Money round-trips inside a DTO, and a null Money stays null")
    void roundTripsInsideADto() {
        // given
        Price price = new Price(Money.vnd(99000), "shirt");

        // when
        String json = mapper.writeValueAsString(price);

        // then
        assertThat(json).isEqualTo("{\"price\":{\"amount\":\"99000\",\"currency\":\"VND\"},\"label\":\"shirt\"}");
        assertThat(mapper.readValue(json, Price.class)).isEqualTo(price);
        assertThat(mapper.readValue("{\"price\":null,\"label\":\"x\"}", Price.class)
                        .price())
                .isNull();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(
            strings = {
                "{\"amount\":125000,\"currency\":\"VND\"}",
                "{\"amount\":\"125000\"}",
                "{\"currency\":\"VND\"}",
                "{\"amount\":\"125000\",\"currency\":\"VND\",\"extra\":1}",
                "{\"amount\":\"1.5\",\"currency\":\"VND\"}",
                "{\"amount\":\"twelve\",\"currency\":\"VND\"}",
                "{\"amount\":\"125000\",\"currency\":\"XXXX\"}",
                "{\"amount\":\"125000\",\"currency\":7}",
                "\"125000 VND\"",
                "[]",
            })
    @DisplayName("Anything but the exact contract form is rejected")
    void rejectsOtherForms(String json) {
        // when / then
        assertThatThrownBy(() -> mapper.readValue(json, Money.class)).isInstanceOf(JacksonException.class);
    }
}
