package com.example.demo.idempotency.fingerprint;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class CanonicalRequestEncoder {
    private final ObjectMapper mapper;

    public CanonicalRequestEncoder(ObjectMapper mapper) { this.mapper = mapper; }

    public byte[] encode(Long principal, String operation, Map<String, ?> inputs, int version) {
        if (version != 1) {
            throw new IllegalStateException("Unsupported idempotency fingerprint version");
        }
        return mapper.writeValueAsBytes(List.of(version, principal, operation, canonical(inputs)));
    }

    private Object canonical(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> ordered = new TreeMap<>();
            map.forEach((key, item) -> ordered.put((String) key, canonical(item)));
            return ordered;
        }
        if (value instanceof List<?> list) {
            List<Object> ordered = new ArrayList<>();
            list.forEach(item -> ordered.add(canonical(item)));
            return ordered;
        }
        if (value == null || value instanceof String || value instanceof Boolean
            || value instanceof Long || value instanceof Integer) {
            return value;
        }
        throw new IllegalArgumentException("Unsupported canonical idempotency input type");
    }
}
