package com.trinhthanh.marketplace.platform.internal.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import com.trinhthanh.marketplace.platform.exception.PlatformErrorCode;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProblemDetailsOpenApiCustomizerTest {

    @Test
    @DisplayName("Publishes every code, sorted, as the enum of the code property")
    void publishesTheCatalog() {
        // given
        OpenAPI openApi = new OpenAPI();
        ProblemDetailsOpenApiCustomizer customizer =
                new ProblemDetailsOpenApiCustomizer(List.of(Arrays.stream(PlatformErrorCode.values())
                        .map(code -> (com.trinhthanh.marketplace.shared.error.ErrorCode) code)
                        .toArray(com.trinhthanh.marketplace.shared.error.ErrorCode[]::new)));

        // when
        customizer.customise(openApi);

        // then
        Schema<?> problem =
                Objects.requireNonNull(openApi.getComponents().getSchemas().get("ProblemDetails"));
        assertThat(problem.getProperties())
                .containsKeys("type", "title", "status", "detail", "instance", "code", "errors", "traceId");
        assertThat(problem.getRequired()).containsExactlyInAnyOrder("type", "title", "status", "detail", "code");
        Schema<?> codeSchema = Objects.requireNonNull(problem.getProperties().get("code"));
        List<String> codes = new ArrayList<>();
        for (Object value : codeSchema.getEnum()) {
            codes.add(value.toString());
        }
        assertThat(codes)
                .hasSize(PlatformErrorCode.values().length)
                .isSorted()
                .contains("NOT_ACCEPTABLE", "PAYLOAD_TOO_LARGE");
        assertThat(openApi.getComponents().getSchemas()).containsKey("FieldViolation");
    }

    @Test
    @DisplayName("Keeps the schemas that are already in the document")
    void keepsExistingSchemas() {
        // given
        OpenAPI openApi = new OpenAPI().components(new Components().addSchemas("Existing", new ObjectSchema()));

        // when
        new ProblemDetailsOpenApiCustomizer(List.of()).customise(openApi);

        // then
        assertThat(openApi.getComponents().getSchemas()).containsKeys("Existing", "ProblemDetails", "FieldViolation");
    }
}
