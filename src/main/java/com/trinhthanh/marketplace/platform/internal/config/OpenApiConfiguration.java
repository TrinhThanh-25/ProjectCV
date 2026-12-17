package com.trinhthanh.marketplace.platform.internal.config;

import com.trinhthanh.marketplace.platform.internal.idempotency.IdempotencyOpenApiCustomizer;
import com.trinhthanh.marketplace.platform.internal.openapi.ErrorCodeCatalog;
import com.trinhthanh.marketplace.platform.internal.openapi.ProblemDetailsOpenApiCustomizer;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The deterministic OpenAPI document (ADR-0020): a fixed {@code servers} entry, {@code info.version} the URI API
 * version, and the Problem Details schema with the error code catalog. Key order comes from
 * {@code springdoc.writer-with-order-by-keys}.
 */
@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

    static final String API_VERSION = "v1";

    @Bean
    OpenAPI marketplaceOpenApi() {
        return new OpenAPI()
                .info(new Info().title("Marketplace API").version(API_VERSION))
                .servers(List.of(new Server().url("/").description("The server that serves this document.")));
    }

    @Bean
    OperationCustomizer idempotencyHeaderCustomizer() {
        return new IdempotencyOpenApiCustomizer();
    }

    @Bean
    OpenApiCustomizer problemDetailsCustomizer() {
        return new ProblemDetailsOpenApiCustomizer(ErrorCodeCatalog.codes());
    }
}
