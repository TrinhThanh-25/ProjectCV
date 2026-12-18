package com.trinhthanh.marketplace.idempotencytarget;

import static com.trinhthanh.marketplace.testsupport.VerifyResetSupport.keyed;

import com.trinhthanh.marketplace.testsupport.RaceSupport;
import com.trinhthanh.marketplace.testsupport.VerifyResetSupport;
import java.util.List;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Shared steps of the Idempotency-Key target tests (plan Q2, Q13..Q18). These tests state the target behaviour of the
 * shared mechanism even where concurrency.md or an ADR says the endpoint takes no key: they are MISSING_CAPABILITY
 * when they fail, and one root cause.
 */
final class Targets {

    private Targets() {}

    /** The request carrying the key of {@code label}. The same label is the same key. */
    static MockHttpServletRequestBuilder key(MockHttpServletRequestBuilder request, String label) {
        return keyed(request, label);
    }

    static MockHttpServletResponse send(MockMvc mvc, MockHttpServletRequestBuilder request) throws Exception {
        return VerifyResetSupport.response(mvc, request);
    }

    /** Sends the same keyed request twice, one after the other. */
    static List<MockHttpServletResponse> twice(MockMvc mvc, MockHttpServletRequestBuilder keyed) throws Exception {
        return List.of(send(mvc, keyed), send(mvc, keyed));
    }

    /** Sends the same keyed request twice, released together. */
    static List<MockHttpServletResponse> together(MockMvc mvc, MockHttpServletRequestBuilder keyed) throws Exception {
        return RaceSupport.raceAll(2, () -> send(mvc, keyed));
    }

    /** What a client sees: the status and the body. A replay must show the same of both. */
    static String seen(MockHttpServletResponse response) throws Exception {
        return response.getStatus() + " " + response.getContentAsString();
    }
}
