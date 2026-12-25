package com.trinhthanh.marketplace.platform.internal.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.jayway.jsonpath.JsonPath;
import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Every endpoint the application maps answers 401 without a token, except the ones its security configuration makes
 * public (testing.md#required-tests). The endpoints are read from the handler mapping, so a new endpoint is covered
 * the moment it exists, and one that was left open by mistake fails here.
 */
@IntegrationTest
@AutoConfigureMockMvc
class SecuredEndpointsIT {

    private static final String OWN_PACKAGE = "com.trinhthanh.marketplace.";

    /** The public endpoints: {@code AuthSecurityConfiguration} and the {@code apiFilterChain} make exactly these permitAll. */
    private static final Set<String> PUBLIC = Set.of(
            "POST /api/v1/auth/register",
            "POST /api/v1/auth/login",
            "POST /api/v1/auth/google",
            "POST /api/v1/auth/refresh",
            "POST /api/v1/auth/password-reset/request",
            "POST /api/v1/auth/password-reset",
            "GET /api/v1/categories",
            "GET /api/v1/products",
            "GET /api/v1/products/{slug}",
            "GET /api/v1/products/{productId}/reviews",
            "GET /api/v1/products/{productId}/review-statistics",
            "GET /api/v1/shops/{slug}",
            "GET /api/v1/vouchers",
            "GET /api/v1/shops/{slug}/vouchers");

    private final MockMvc mvc;
    private final RequestMappingHandlerMapping mappings;

    SecuredEndpointsIT(MockMvc mvc, @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings) {
        this.mvc = mvc;
        this.mappings = mappings;
    }

    @Test
    @DisplayName("Every endpoint that is not public answers 401 AUTHENTICATION_REQUIRED without a token")
    void everyNonPublicEndpointNeedsAToken() throws Exception {
        // given
        List<String> endpoints = endpoints();
        assertThat(endpoints).as("endpoints found in the handler mapping").hasSizeGreaterThan(10);

        // when / then
        List<String> open = new ArrayList<>();
        for (String endpoint : endpoints) {
            if (PUBLIC.contains(endpoint)) {
                continue;
            }
            String[] parts = endpoint.split(" ", 2);
            var response = mvc.perform(request(HttpMethod.valueOf(parts[0]), parts[1])
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andReturn()
                    .getResponse();
            String code =
                    response.getStatus() == 401 ? JsonPath.<String>read(response.getContentAsString(), "$.code") : "";
            if (response.getStatus() != 401 || !"AUTHENTICATION_REQUIRED".equals(code)) {
                open.add(endpoint + " -> " + response.getStatus());
            }
        }
        assertThat(open)
                .as("endpoints that did not answer 401 AUTHENTICATION_REQUIRED")
                .isEmpty();
    }

    @Test
    @DisplayName("Every public endpoint is still mapped, so the list above cannot go stale")
    void thePublicListMatchesTheMappings() {
        // when / then
        assertThat(endpoints()).containsAll(PUBLIC);
    }

    /** {@code METHOD /path} for every mapping of ours, a path variable filled with a random UUID. */
    private List<String> endpoints() {
        List<String> endpoints = new ArrayList<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry :
                mappings.getHandlerMethods().entrySet()) {
            if (!entry.getValue().getBeanType().getName().startsWith(OWN_PACKAGE)
                    || entry.getValue().getBeanType().getName().contains(".testsupport.")) {
                continue;
            }
            var patterns = entry.getKey().getPathPatternsCondition();
            if (patterns == null) {
                continue;
            }
            var methods = entry.getKey().getMethodsCondition().getMethods();
            for (var pattern : patterns.getPatterns()) {
                String raw = pattern.getPatternString();
                String path = raw.replaceAll("\\{[^}]+}", UUID.randomUUID().toString());
                if (methods.isEmpty()) {
                    endpoints.add("GET " + path);
                }
                for (var method : methods) {
                    // A public endpoint keeps its path variables, so the PUBLIC list can name it.
                    endpoints.add(method.name() + " " + (PUBLIC.contains(method.name() + " " + raw) ? raw : path));
                }
            }
        }
        return endpoints;
    }
}
