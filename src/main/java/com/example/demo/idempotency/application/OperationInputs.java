package com.example.demo.idempotency.application;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Explicit typed business inputs; nulls are intentional, not mutable database state. */
public final class OperationInputs {
    private OperationInputs() {}

    public static Map<String, Object> of(Object... pairs) {
        if (pairs.length % 2 != 0) throw new IllegalArgumentException("Expected named input pairs");
        Map<String, Object> values = new LinkedHashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            values.put((String) pairs[index], pairs[index + 1]);
        }
        return Collections.unmodifiableMap(values);
    }
}
