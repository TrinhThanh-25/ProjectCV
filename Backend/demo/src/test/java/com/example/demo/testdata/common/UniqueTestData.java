package com.example.demo.testdata.common;

import java.util.UUID;

public final class UniqueTestData {

    private UniqueTestData() {}

    public static String unique(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "");
    }
}
