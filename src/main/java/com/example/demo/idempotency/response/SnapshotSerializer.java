package com.example.demo.idempotency.response;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class SnapshotSerializer {
    private static final List<String> ALLOWED = List.of(HttpHeaders.CONTENT_TYPE,
        HttpHeaders.LOCATION, HttpHeaders.CACHE_CONTROL, HttpHeaders.CONTENT_LANGUAGE);
    private final ObjectMapper mapper;

    public SnapshotSerializer(ObjectMapper mapper) { this.mapper = mapper; }

    public HttpResponseSnapshot snapshot(int status, Object body, Map<String, List<String>> headers) {
        Map<String, List<String>> safe = new LinkedHashMap<>();
        headers.forEach((name, values) -> ALLOWED.stream().filter(name::equalsIgnoreCase)
            .findFirst().ifPresent(allowed -> safe.put(allowed, List.copyOf(values))));
        if (body != null) {
            safe.putIfAbsent(HttpHeaders.CONTENT_TYPE, List.of("application/json"));
        }
        if (status == 204 && body != null) {
            throw new IllegalArgumentException("A 204 response cannot have a representation");
        }
        return new HttpResponseSnapshot(status, body == null ? new byte[0] : mapper.writeValueAsBytes(body), safe);
    }
}
