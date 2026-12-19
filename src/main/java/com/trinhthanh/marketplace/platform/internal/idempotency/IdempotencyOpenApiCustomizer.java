package com.trinhthanh.marketplace.platform.internal.idempotency;

import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.idempotency.Idempotent;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.core.MethodParameter;
import org.springframework.web.method.HandlerMethod;

/** Documents {@link IdempotentRequest} as a required {@code Idempotency-Key} header of format {@code uuid}. */
public final class IdempotencyOpenApiCustomizer implements OperationCustomizer {

    static {
        // The record is bound by IdempotentRequestResolver, not from the query string.
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(IdempotentRequest.class);
    }

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        for (MethodParameter parameter : handlerMethod.getMethodParameters()) {
            if (IdempotentRequest.class.equals(parameter.getParameterType())) {
                operation.addParametersItem(new HeaderParameter()
                        .name(IdempotencyBodyFilter.HEADER)
                        .required(!parameter.isOptional())
                        .schema(new io.swagger.v3.oas.models.media.UUIDSchema()));
            }
        }
        if (handlerMethod.hasMethodAnnotation(Idempotent.class)) {
            operation.addParametersItem(new HeaderParameter()
                    .name(IdempotencyBodyFilter.HEADER)
                    .required(false)
                    .schema(new io.swagger.v3.oas.models.media.UUIDSchema()));
        }
        return operation;
    }
}
