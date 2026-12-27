package com.trinhthanh.marketplace.platform.internal.idempotency;

import com.trinhthanh.marketplace.platform.exception.PlatformErrorCode;
import com.trinhthanh.marketplace.platform.internal.error.FieldViolation;
import com.trinhthanh.marketplace.platform.internal.error.ProblemResponseWriter;
import com.trinhthanh.marketplace.platform.internal.error.RequestBodyTooLargeException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * For a request that carries {@code Idempotency-Key} only: reads the raw body (already bounded by the request size
 * limit before this filter), hashes method, path and body with SHA-256 into a request attribute, parses the key once into another, and hands the same
 * bytes on to the controller. Every other request is untouched.
 */
public final class IdempotencyBodyFilter extends OncePerRequestFilter {

    public static final String HEADER = "Idempotency-Key";
    static final String HASH_ATTRIBUTE = IdempotencyBodyFilter.class.getName() + ".hash";
    /** The parsed key, a {@link UUID}; absent when the header is missing or invalid. */
    static final String KEY_ATTRIBUTE = IdempotencyBodyFilter.class.getName() + ".key";
    /** Set to {@code true} when the header is present but blank or not a UUID. */
    static final String INVALID_ATTRIBUTE = IdempotencyBodyFilter.class.getName() + ".invalid";

    static final String INVALID_DETAIL = "Invalid request header.";
    static final List<FieldViolation> INVALID_VIOLATIONS = List.of(new FieldViolation(HEADER, "must be a UUID"));

    private final ProblemResponseWriter writer;

    public IdempotencyBodyFilter(ProblemResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HEADER);
        if (header == null) {
            chain.doFilter(request, response);
            return;
        }
        byte[] body;
        try {
            body = request.getInputStream().readAllBytes();
        } catch (RequestBodyTooLargeException e) {
            writer.write(request, response, PlatformErrorCode.PAYLOAD_TOO_LARGE, null);
            return;
        }
        MessageDigest sha = sha256();
        sha.update(request.getMethod().getBytes(StandardCharsets.UTF_8));
        sha.update((byte) ' ');
        sha.update(request.getRequestURI().getBytes(StandardCharsets.UTF_8));
        sha.update((byte) ' ');
        request.setAttribute(HASH_ATTRIBUTE, HexFormat.of().formatHex(sha.digest(body)));
        try {
            request.setAttribute(KEY_ATTRIBUTE, UUID.fromString(header.strip()));
        } catch (IllegalArgumentException e) { // a blank header lands here too
            request.setAttribute(INVALID_ATTRIBUTE, true);
        }
        chain.doFilter(new ReplayableRequest(request, body), response);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class ReplayableRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        ReplayableRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream in = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public int read() {
                    return in.read();
                }

                @Override
                public int read(byte[] b, int off, int len) {
                    return in.read(b, off, len);
                }

                @Override
                public boolean isFinished() {
                    return in.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener readListener) {
                    throw new UnsupportedOperationException();
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            String encoding = getCharacterEncoding();
            Charset charset = encoding == null ? StandardCharsets.ISO_8859_1 : Charset.forName(encoding);
            return new BufferedReader(new InputStreamReader(getInputStream(), charset));
        }
    }
}
