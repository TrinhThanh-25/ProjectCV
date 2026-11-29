package com.trinhthanh.marketplace.platform.internal.openapi;

import com.trinhthanh.marketplace.shared.error.ErrorCode;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import java.util.Comparator;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;

/**
 * Publishes the Problem Details schema, with every {@link ErrorCode} constant as the enum of {@code code}
 * (api.md#error-code-catalog). The committed spec is the catalog, so adding a code without regenerating it fails the
 * drift test.
 */
public final class ProblemDetailsOpenApiCustomizer implements OpenApiCustomizer {

    static final String PROBLEM_DETAILS = "ProblemDetails";
    static final String FIELD_VIOLATION = "FieldViolation";

    private final List<ErrorCode> codes;

    public ProblemDetailsOpenApiCustomizer(List<ErrorCode> codes) {
        this.codes = List.copyOf(codes);
    }

    @Override
    public void customise(OpenAPI openApi) {
        Components components = openApi.getComponents();
        if (components == null) {
            components = new Components();
            openApi.setComponents(components);
        }
        components.addSchemas(FIELD_VIOLATION, fieldViolation());
        components.addSchemas(PROBLEM_DETAILS, problemDetails());
    }

    private static ObjectSchema fieldViolation() {
        ObjectSchema schema = new ObjectSchema();
        schema.setDescription("One rejected field.");
        schema.addProperty("field", text("The field, or the object for a global rule."));
        schema.addProperty("message", text("Why it was rejected, in English."));
        schema.setRequired(List.of("field", "message"));
        return schema;
    }

    private ObjectSchema problemDetails() {
        List<String> names = codes.stream()
                .map(ErrorCode::name)
                .sorted(Comparator.naturalOrder())
                .toList();

        StringSchema type = text("Always about:blank.");
        type.setDefault("about:blank");
        IntegerSchema status = new IntegerSchema();
        status.setFormat("int32");
        status.setDescription("The HTTP status.");
        StringSchema code = text("The stable, machine-readable error code. Clients localise by it.");
        code.setEnum(names);
        ArraySchema errors = new ArraySchema();
        errors.setDescription("The failed fields of a VALIDATION_FAILED response.");
        Schema<Object> violation = new Schema<>();
        violation.set$ref("#/components/schemas/" + FIELD_VIOLATION);
        errors.setItems(violation);

        ObjectSchema schema = new ObjectSchema();
        schema.setDescription("RFC 9457 Problem Details. The code is the only problem identity (ADR-0019).");
        schema.addProperty("type", type);
        schema.addProperty("title", text("The HTTP status phrase."));
        schema.addProperty("status", status);
        schema.addProperty("detail", text("The English message."));
        schema.addProperty("instance", text("The request path."));
        schema.addProperty("code", code);
        schema.addProperty("errors", errors);
        schema.addProperty("traceId", text("The trace ID of the request."));
        schema.setRequired(List.of("type", "title", "status", "detail", "code"));
        return schema;
    }

    private static StringSchema text(String description) {
        StringSchema schema = new StringSchema();
        schema.setDescription(description);
        return schema;
    }
}
