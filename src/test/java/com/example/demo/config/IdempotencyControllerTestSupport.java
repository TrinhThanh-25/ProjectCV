package com.example.demo.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import com.example.demo.cart.repository.CartRepository;
import com.example.demo.idempotency.application.CurrentAuthorization;
import com.example.demo.idempotency.application.IdempotencyExecutor;
import com.example.demo.idempotency.application.IdempotencyKeyValidator;
import com.example.demo.idempotency.response.HttpResponseSnapshot;
import com.example.demo.order.service.OrderItemService;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** MVC slices mock the transaction engine; real replay/atomicity is verified by PostgreSQL ITs. */
public abstract class IdempotencyControllerTestSupport extends ControllerTestSupport {
    @MockitoBean protected IdempotencyExecutor executor;
    @MockitoBean protected CurrentAuthorization currentAuthorization;
    @MockitoBean protected CartRepository cartRepository;
    @MockitoBean protected OrderItemService orderItems;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void domainCallbackAtTheMockedApplicationBoundary() {
        doAnswer(invocation -> {
            IdempotencyKeyValidator.validate(invocation.getArgument(2));
            ((Runnable) invocation.getArgument(4)).run();
            return ((Callable<HttpResponseSnapshot>) invocation.getArgument(5)).call();
        }).when(executor).execute(any(), any(), any(), any(), any(), any());
    }
}
