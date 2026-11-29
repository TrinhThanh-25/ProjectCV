package com.example.demo.order.controller;

import static com.example.demo.testdata.common.PaginationTestData.pageable;
import static com.example.demo.testdata.common.PaginationTestData.pageResponse;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.only;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.common.exception.DataConsistencyException;
import com.example.demo.common.exception.ResourceNotFoundException;
import com.example.demo.config.IdempotencyControllerTestSupport;
import com.example.demo.idempotency.response.SnapshotSerializer;
import org.springframework.context.annotation.Import;
import com.example.demo.order.application.OrderCommandApplicationService;
import com.example.demo.order.dto.response.OrderResponse;
import com.example.demo.order.dto.response.OrderSummaryResponse;
import com.example.demo.order.service.OrderService;
import com.example.demo.payment.exception.PaymentProcessingException;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@Import({OrderCommandApplicationService.class, SnapshotSerializer.class})
@WebMvcTest(OrderController.class)
class OrderControllerTest extends IdempotencyControllerTestSupport {

    @MockitoBean
    OrderService orderService;

    @Test
    void getOrdersForUser_shouldReturnOkWithOwnedOrderList() throws Exception {
        OrderSummaryResponse response = new OrderSummaryResponse();
        response.setId(6L);
        when(orderService.getOrdersForUser(1L, pageable("placedAt"))).thenReturn(pageResponse(List.of(response)));
        mvc.perform(get("/api/me/orders"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(6));

        verify(orderService).getOrdersForUser(1L, pageable("placedAt"));
    }

    @Test
    void getOrder_shouldReturnOkWithOwnedOrder() throws Exception {
        OrderResponse response = new OrderResponse();
        response.setId(6L);
        when(orderService.getOrder(1L, 6L)).thenReturn(response);
        mvc.perform(get("/api/me/orders/6"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(6));
    }

    @Test
    void getOrder_shouldReturnNotFound_whenOrderBelongsToAnotherUser() throws Exception {
        when(orderService.getOrder(1L, 99L)).thenThrow(new ResourceNotFoundException("Order"));
        mvc.perform(get("/api/me/orders/99"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Order"));
    }

    @Test
    void payForOrder_shouldReturnOkForPostWithAuthenticatedUser() throws Exception {
        mvc.perform(post("/api/me/orders/6/pay").with(csrf()).header("Idempotency-Key", "mvc-unit-command"))
            .andExpect(status().isOk())
            .andExpect(content().string(""));

        verify(orderService).payForOrder(1L, 6L);
    }

    @ParameterizedTest(name = "{0} → sanitized HTTP 500")
    @MethodSource("internalFailures")
    void payForOrder_shouldReturnSanitizedInternalServerError_whenCustomInternalFailureOccurs(
        RuntimeException exception
    ) throws Exception {
        doThrow(exception).when(orderService).payForOrder(1L, 6L);

        mvc.perform(post("/api/me/orders/6/pay").with(csrf()).header("Idempotency-Key", "mvc-unit-command"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.status").value(500))
            .andExpect(jsonPath("$.message").value("Internal server error"))
            .andExpect(jsonPath("$.path").value("/api/me/orders/6/pay"))
            .andExpect(jsonPath("$.fieldErrors").isEmpty());

        verify(orderService).payForOrder(1L, 6L);
    }

    @ParameterizedTest(name = "only authority={0} → forbidden")
    @ValueSource(strings = { "ORDER_MANAGE", "PAYMENT_MANAGE" })
    void payForOrder_shouldReturnForbidden_whenEitherRequiredPermissionIsMissing(String authority)
        throws Exception {
        mvc.perform(
            post("/api/me/orders/6/pay")
                .with(jwt().jwt(token -> token.claim("userId", 1L))
                    .authorities(new SimpleGrantedAuthority(authority)))
                .with(csrf()).header("Idempotency-Key", "mvc-unit-command")
        ).andExpect(status().isForbidden());

        verifyNoInteractions(orderService);
    }

    @Test
    void payForOrder_shouldReturnForbidden_whenCsrfIsMissing() throws Exception {
        mvc.perform(post("/api/me/orders/6/pay")).andExpect(status().isForbidden());

        verifyNoInteractions(orderService);
    }

    @Test
    void payForOrder_shouldReturnMethodNotAllowed_whenRequestUsesGet() throws Exception {
        mvc.perform(get("/api/me/orders/6/pay")).andExpect(status().isMethodNotAllowed());

        verifyNoInteractions(orderService);
    }

    private static Stream<RuntimeException> internalFailures() {
        return Stream.of(
            new DataConsistencyException("Private database detail"),
            new PaymentProcessingException("Private gateway detail")
        );
    }
}
