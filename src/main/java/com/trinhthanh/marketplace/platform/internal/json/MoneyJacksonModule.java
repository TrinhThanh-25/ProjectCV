package com.trinhthanh.marketplace.platform.internal.json;

import com.trinhthanh.marketplace.shared.money.Money;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

/**
 * The JSON form of {@link Money} (api.md#payloads): {@code { "amount": "125000", "currency": "VND" }}, with the amount
 * as a decimal string. {@code shared} {@code Money} carries no Jackson annotations, so the contract lives here.
 */
public final class MoneyJacksonModule extends SimpleModule {

    private static final long serialVersionUID = 1L;

    static final String AMOUNT = "amount";
    static final String CURRENCY = "currency";

    public MoneyJacksonModule() {
        super("MoneyJacksonModule");
        addSerializer(Money.class, new MoneySerializer());
        addDeserializer(Money.class, new MoneyDeserializer());
    }

    private static final class MoneySerializer extends ValueSerializer<Money> {

        @Override
        public void serialize(Money value, JsonGenerator generator, SerializationContext context) {
            generator.writeStartObject();
            generator.writeStringProperty(AMOUNT, value.amountAsString());
            generator.writeStringProperty(CURRENCY, value.currency().getCurrencyCode());
            generator.writeEndObject();
        }
    }

    /** Strict: exactly the two string properties. A JSON number for the amount is rejected, never rounded. */
    private static final class MoneyDeserializer extends ValueDeserializer<Money> {

        @Override
        public Money deserialize(JsonParser parser, DeserializationContext context) {
            if (parser.currentToken() != JsonToken.START_OBJECT) {
                return context.reportInputMismatch(Money.class, "Money must be an object with amount and currency");
            }
            String amount = null;
            String currency = null;
            while (parser.nextToken() == JsonToken.PROPERTY_NAME) {
                String name = parser.currentName();
                parser.nextToken();
                if (AMOUNT.equals(name)) {
                    amount = requireString(parser, context, AMOUNT);
                } else if (CURRENCY.equals(name)) {
                    currency = requireString(parser, context, CURRENCY);
                } else {
                    return context.reportInputMismatch(Money.class, "Unknown property of Money: %s", name);
                }
            }
            if (amount == null || currency == null) {
                return context.reportInputMismatch(Money.class, "Money needs both amount and currency");
            }
            try {
                return Money.of(amount, currency);
            } catch (IllegalArgumentException e) {
                return context.reportInputMismatch(Money.class, "Invalid money: %s", e.getMessage());
            }
        }

        private static String requireString(JsonParser parser, DeserializationContext context, String name) {
            if (parser.currentToken() != JsonToken.VALUE_STRING) {
                return context.reportInputMismatch(Money.class, "Money %s must be a string", name);
            }
            return parser.getString();
        }
    }
}
