package com.example.demo.testdata.common;

import java.math.BigDecimal;

public final class MoneyTestData {

    private MoneyTestData() {}

    public static BigDecimal money(String value) {
        return new BigDecimal(value);
    }
}
