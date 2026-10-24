package com.example.demo.cart.controller;

import static com.example.demo.testdata.cart.CartTestData.cart;
import static com.example.demo.testdata.cart.CartTestData.cartItemRequest;
import static com.example.demo.testdata.cart.CartTestData.cartResponse;
import static com.example.demo.testdata.cart.CartTestData.checkoutRequest;
import static com.example.demo.testdata.cart.CartTestData.platformVoucherRequest;
import static com.example.demo.testdata.cart.CartTestData.selectionRequest;
import static com.example.demo.testdata.cart.CartTestData.shopVoucherRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.cart.dto.request.CartItemRequest;
import com.example.demo.cart.dto.request.CartPlatformVoucherRequest;
import com.example.demo.cart.dto.request.CartShopVoucherRequest;
import com.example.demo.cart.dto.request.CheckoutRequest;
import com.example.demo.cart.dto.request.SelectionRequest;
import com.example.demo.cart.dto.response.CartResponse;
import com.example.demo.cart.exception.NoSelectedCartItemsException;
import com.example.demo.cart.service.CartService;
import com.example.demo.config.ControllerTestSupport;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(CartController.class)
class CartControllerTest extends ControllerTestSupport {

    @MockitoBean
    CartService cartService;

    @Test
    void getCart_shouldReturnAuthenticatedUsersCart() throws Exception {
        when(cartService.getCart(1L)).thenReturn(
            CartResponse.builder().id(11L).totalPrice(BigDecimal.TEN).build()
        );
        mvc.perform(get("/api/me/cart"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(11))
            .andExpect(jsonPath("$.totalPrice").value(10));
    }

    @Test
    void getCart_shouldRejectAnonymousRequest() throws Exception {
        TestSecurityContextHolder.clearContext();
        mvc.perform(get("/api/me/cart")).andExpect(status().isUnauthorized());

        verifyNoInteractions(cartService);
    }

    @Test
    void getCart_shouldRejectMissingCartPermission() throws Exception {
        mvc.perform(get("/api/me/cart").with(jwt().authorities())).andExpect(
            status().isForbidden()
        );

        verifyNoInteractions(cartService);
    }

    @Test
    void addCartItem_shouldBindVariantAndQuantity() throws Exception {
        when(cartService.addCartItem(eq(1L), any())).thenReturn(cartResponse());
        mvc.perform(
            post("/api/me/cart/items")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(cartItemRequest()))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(11));
        ArgumentCaptor<CartItemRequest> captor = ArgumentCaptor.forClass(CartItemRequest.class);

        verify(cartService).addCartItem(eq(1L), captor.capture());

        assertThat(captor.getValue().getProductVariantId()).isEqualTo(4L);
        assertThat(captor.getValue().getQuantity()).isEqualTo(2);
    }

    @ParameterizedTest(name = "quantity={0} → bad request")
    @NullSource
    @ValueSource(ints = { 0, -1 })
    void addCartItem_shouldRejectInvalidQuantityBeforeCallingService(Integer quantity)
        throws Exception {
        CartItemRequest request = cartItemRequest();
        request.setQuantity(quantity);
        mvc.perform(
            post("/api/me/cart/items")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(cartService);
    }

    @Test
    void addCartItem_shouldRejectMalformedJsonBeforeCallingService() throws Exception {
        mvc.perform(
            post("/api/me/cart/items")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":")
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(cartService);
    }

    @Test
    void addCartItem_shouldRejectMissingCsrf() throws Exception {
        mvc.perform(
            post("/api/me/cart/items")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(cartItemRequest()))
        ).andExpect(status().isForbidden());

        verifyNoInteractions(cartService);
    }

    @Test
    void updateCartItem_shouldUseItemIdAndRequest() throws Exception {
        when(cartService.updateCartItem(eq(1L), eq(13L), any())).thenReturn(cartResponse());
        mvc.perform(
            put("/api/me/cart/items/13")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(cartItemRequest()))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(11));

        verify(cartService).updateCartItem(
            eq(1L),
            eq(13L),
            argThat(r -> r.getProductVariantId().equals(4L) && r.getQuantity() == 2)
        );
    }

    @Test
    void deleteCartItem_shouldUseAuthenticatedOwnerAndItemId() throws Exception {
        mvc.perform(delete("/api/me/cart/items/13").with(csrf()))
            .andExpect(status().isNoContent())
            .andExpect(content().string(""));

        verify(cartService).deleteCartItem(1L, 13L);
    }

    @Test
    void updateItemSelection_shouldBindSelection() throws Exception {
        SelectionRequest request = selectionRequest(false);
        when(cartService.updateItemSelection(eq(1L), eq(13L), any())).thenReturn(cartResponse());
        mvc.perform(
            put("/api/me/cart/items/13/selection")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(11));

        verify(cartService).updateItemSelection(
            eq(1L),
            eq(13L),
            argThat(r -> Boolean.FALSE.equals(r.getSelected()))
        );
    }

    @Test
    void updateAllSelections_shouldBindSelection() throws Exception {
        SelectionRequest request = selectionRequest(true);
        when(cartService.updateAllSelections(eq(1L), any())).thenReturn(cartResponse());
        mvc.perform(
            put("/api/me/cart/selection")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(11));

        verify(cartService).updateAllSelections(
            eq(1L),
            argThat(r -> Boolean.TRUE.equals(r.getSelected()))
        );
    }

    @Test
    void applyPlatformVoucher_shouldBindVoucherId() throws Exception {
        CartPlatformVoucherRequest request = platformVoucherRequest();
        when(cartService.applyPlatformVoucher(eq(1L), any())).thenReturn(cartResponse());
        mvc.perform(
            put("/api/me/cart/platform-voucher")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(11));

        verify(cartService).applyPlatformVoucher(
            eq(1L),
            argThat(r -> r.getPlatformVoucherId().equals(7L))
        );
    }

    @Test
    void removePlatformVoucher_shouldUseAuthenticatedOwner() throws Exception {
        when(cartService.removePlatformVoucher(1L)).thenReturn(cartResponse());
        mvc.perform(delete("/api/me/cart/platform-voucher").with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(11));

        verify(cartService).removePlatformVoucher(1L);
    }

    @Test
    void applyShopVoucher_shouldBindShopAndVoucherId() throws Exception {
        CartShopVoucherRequest request = shopVoucherRequest();
        when(cartService.applyShopVoucher(eq(1L), eq(2L), any())).thenReturn(cartResponse());
        mvc.perform(
            put("/api/me/cart/shops/2/voucher")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(11));

        verify(cartService).applyShopVoucher(
            eq(1L),
            eq(2L),
            argThat(r -> r.getShopVoucherId().equals(8L))
        );
    }

    @Test
    void removeShopVoucher_shouldUseAuthenticatedOwnerAndShopId() throws Exception {
        when(cartService.removeShopVoucher(1L, 2L)).thenReturn(cartResponse());
        mvc.perform(delete("/api/me/cart/shops/2/voucher").with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(11));

        verify(cartService).removeShopVoucher(1L, 2L);
    }

    @Test
    void checkout_shouldBindAddressAndPaymentMethod() throws Exception {
        CheckoutRequest request = checkoutRequest();
        when(cartService.checkout(eq(1L), any())).thenReturn(cartResponse());
        mvc.perform(
            post("/api/me/cart/checkout")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(11));

        verify(cartService).checkout(
            eq(1L),
            argThat(
                r ->
                    r.getAddressId().equals(request.getAddressId()) &&
                    r.getPaymentMethod() == request.getPaymentMethod()
            )
        );
    }

    @Test
    void checkout_shouldReturnCustomBadRequest_whenNoItemsAreSelected() throws Exception {
        CheckoutRequest request = checkoutRequest();
        when(cartService.checkout(eq(1L), any())).thenThrow(
            new NoSelectedCartItemsException("Select at least one item")
        );

        mvc.perform(
            post("/api/me/cart/checkout")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value("Select at least one item"))
            .andExpect(jsonPath("$.path").value("/api/me/cart/checkout"))
            .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void checkout_shouldRejectMissingPaymentMethodBeforeCallingService() throws Exception {
        CheckoutRequest request = checkoutRequest();
        request.setPaymentMethod(null);
        mvc.perform(
            post("/api/me/cart/checkout")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(cartService);
    }

    @ParameterizedTest(name = "addressId={0} → bad request")
    @NullSource
    @ValueSource(longs = { 0L, -1L })
    void checkout_shouldRejectInvalidAddressIdBeforeCallingService(Long addressId)
        throws Exception {
        CheckoutRequest request = checkoutRequest();
        request.setAddressId(addressId);

        mvc.perform(
            post("/api/me/cart/checkout")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(cartService);
    }

    @Test
    void checkout_shouldRejectUnknownPaymentMethodBeforeCallingService() throws Exception {
        mvc.perform(
            post("/api/me/cart/checkout")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"addressId\":2,\"paymentMethod\":\"UNKNOWN\"}")
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(cartService);
    }
}
