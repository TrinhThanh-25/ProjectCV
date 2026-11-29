package com.example.demo.idempotency.response;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

public record HttpResponseSnapshot(int status, byte[] body, Map<String, List<String>> headers) {
    public HttpResponseSnapshot {
        if (status < 200 || status > 299 || body == null || headers == null) {
            throw new IllegalArgumentException("Only complete successful snapshots are supported");
        }
        body = body.clone();
        headers = headers.entrySet().stream().collect(Collectors.toUnmodifiableMap(
            Map.Entry::getKey, entry -> List.copyOf(entry.getValue())));
    }

    @Override
    public byte[] body() { return body.clone(); }

    public ResponseEntity<byte[]> toResponse() {
        HttpHeaders responseHeaders = new HttpHeaders();
        headers.forEach(responseHeaders::put);
        return ResponseEntity.status(status).headers(responseHeaders).body(body());
    }

    @Override
    public String toString() { return "HttpResponseSnapshot[status=" + status + ", bytes=" + body.length + "]"; }
}
