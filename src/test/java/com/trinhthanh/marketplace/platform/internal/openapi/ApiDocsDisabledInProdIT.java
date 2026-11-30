package com.trinhthanh.marketplace.platform.internal.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.trinhthanh.marketplace.testsupport.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** security.md#transport-and-exposure: the live spec and Swagger UI are off in {@code prod}. */
@IntegrationTest
@ActiveProfiles({"test", "prod"})
// prod refuses to start without an issuer (security.md#access-token)
@TestPropertySource(properties = "marketplace.security.jwt.issuer=https://api.example.test")
@AutoConfigureMockMvc
class ApiDocsDisabledInProdIT {

    private final MockMvc mvc;
    private final Environment environment;

    ApiDocsDisabledInProdIT(MockMvc mvc, Environment environment) {
        this.mvc = mvc;
        this.environment = environment;
    }

    @Test
    @DisplayName("Under the prod profile the API docs and Swagger UI are switched off and not served")
    void docsAreOffInProd() throws Exception {
        // when / then
        assertThat(environment.getProperty("springdoc.api-docs.enabled")).isEqualTo("false");
        assertThat(environment.getProperty("springdoc.swagger-ui.enabled")).isEqualTo("false");
        for (String path : List.of("/v3/api-docs", "/v3/api-docs.yaml", "/swagger-ui/index.html", "/swagger-ui.html")) {
            int status = mvc.perform(get(path)).andReturn().getResponse().getStatus();
            assertThat(status).as(path).isIn(401, 403, 404);
        }
    }
}
