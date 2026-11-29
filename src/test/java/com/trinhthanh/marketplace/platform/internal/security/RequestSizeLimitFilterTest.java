package com.trinhthanh.marketplace.platform.internal.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.trinhthanh.marketplace.platform.internal.error.ProblemResponseWriter;
import com.trinhthanh.marketplace.platform.internal.error.RequestBodyTooLargeException;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestSizeLimitFilterTest {

    private static final long LIMIT = 16;

    private final RequestSizeLimitFilter filter = new RequestSizeLimitFilter(LIMIT, new ProblemResponseWriter());

    /** A request that declares no length, like a chunked one. */
    private static MockHttpServletRequest chunked(byte[] body) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/me/named") {
            @Override
            public long getContentLengthLong() {
                return -1;
            }
        };
        request.setContent(body);
        return request;
    }

    @Test
    @DisplayName("A declared Content-Length over the limit is answered 413 without reaching the application")
    void refusesADeclaredOversizeBody() throws Exception {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/me/named");
        request.setContent(new byte[(int) LIMIT + 1]);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reached = new AtomicBoolean();

        // when
        filter.doFilter(request, response, (req, res) -> reached.set(true));

        // then
        assertThat(reached).isFalse();
        assertThat(response.getStatus()).isEqualTo(413);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString())
                .contains("\"code\":\"PAYLOAD_TOO_LARGE\"")
                .contains("\"status\":413")
                .contains("\"instance\":\"/api/v1/me/named\"");
    }

    @Test
    @DisplayName("A body within the limit passes through and can be read in full")
    void letsASmallBodyThrough() throws Exception {
        // given
        byte[] body = new byte[(int) LIMIT];
        MockHttpServletResponse response = new MockHttpServletResponse();
        long[] bytesRead = new long[1];

        // when
        filter.doFilter(chunked(body), response, (req, res) -> {
            try (InputStream in = req.getInputStream()) {
                bytesRead[0] = in.readAllBytes().length;
            }
        });

        // then
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(bytesRead[0]).isEqualTo(LIMIT);
    }

    @Test
    @DisplayName("A body with no declared length fails the read once it passes the limit")
    void failsAChunkedBodyWhileReading() {
        // given
        byte[] body = new byte[(int) LIMIT + 1];

        // when / then
        assertThatThrownBy(() -> filter.doFilter(chunked(body), new MockHttpServletResponse(), (req, res) -> {
                    try (InputStream in = req.getInputStream()) {
                        in.readAllBytes();
                    }
                }))
                .isInstanceOf(RequestBodyTooLargeException.class);
    }

    @Test
    @DisplayName("Reading the body as characters is limited too")
    void limitsTheReader() {
        // given
        byte[] body = new byte[(int) LIMIT + 1];

        // when / then
        assertThatThrownBy(() -> filter.doFilter(chunked(body), new MockHttpServletResponse(), (req, res) -> {
                    try (var reader = req.getReader()) {
                        reader.transferTo(java.io.Writer.nullWriter());
                    }
                }))
                .isInstanceOf(RequestBodyTooLargeException.class);
    }

    @Test
    @DisplayName("Single-byte reads are counted too")
    void countsSingleByteReads() {
        // given
        byte[] body = new byte[(int) LIMIT + 1];

        // when / then
        assertThatThrownBy(() -> filter.doFilter(chunked(body), new MockHttpServletResponse(), (req, res) -> {
                    InputStream in = req.getInputStream();
                    while (in.read() >= 0) {
                        // keep reading
                    }
                }))
                .isInstanceOf(RequestBodyTooLargeException.class);
    }

    @Test
    @DisplayName("The wrapped stream reports readiness and completion like the original")
    void delegatesStreamState() throws IOException {
        // given
        MockHttpServletRequest request = chunked(new byte[0]);
        boolean[] seen = new boolean[2];

        // when
        try {
            filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
                var in = req.getInputStream();
                seen[0] = in.isReady();
                in.readAllBytes();
                seen[1] = in.isFinished();
            });
        } catch (jakarta.servlet.ServletException e) {
            throw new IllegalStateException(e);
        }

        // then
        assertThat(seen).containsExactly(true, true);
    }
}
