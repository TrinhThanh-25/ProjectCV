package com.trinhthanh.marketplace.order.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.order.internal.service.BuyNow;
import com.trinhthanh.marketplace.order.internal.service.BuyNowQuoteService;
import com.trinhthanh.marketplace.order.internal.service.CheckoutService;
import com.trinhthanh.marketplace.order.internal.web.buyer.request.CheckoutRequest;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.BuyNowQuoteResponse;
import com.trinhthanh.marketplace.order.internal.web.buyer.response.CheckoutResponse;
import com.trinhthanh.marketplace.platform.api.IdempotentRequest;
import com.trinhthanh.marketplace.shared.image.ImageUrls;
import com.trinhthanh.marketplace.user.id.AddressId;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The caller's Checkouts: turning the selected Cart items into Orders. */
@RestController
@RequestMapping("/api/v1/me/checkouts")
class CheckoutController {

    private final CheckoutService checkouts;
    private final BuyNowQuoteService quotes;
    private final CurrentUserApi currentUser;
    private final ImageUrls imageUrls;

    CheckoutController(
            CheckoutService checkouts, BuyNowQuoteService quotes, CurrentUserApi currentUser, ImageUrls imageUrls) {
        this.checkouts = checkouts;
        this.quotes = quotes;
        this.currentUser = currentUser;
        this.imageUrls = imageUrls;
    }

    @ApiResponse(responseCode = "201", description = "The Checkout with one Order per Shop and its Payment")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "403", description = "IDENTITY_EMAIL_NOT_VERIFIED", content = @Content)
    @ApiResponse(responseCode = "404", description = "PROMOTION_VOUCHER_NOT_FOUND", content = @Content)
    @ApiResponse(responseCode = "409", description = "INVENTORY_INSUFFICIENT_STOCK", content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "ORDER_NO_SELECTED_ITEMS, ORDER_OWN_PRODUCT,"
                    + " ORDER_ITEMS_UNAVAILABLE (items[] lists cartItemId, null on buy now, variantId and reason),"
                    + " ORDER_VOUCHER_INELIGIBLE (voucherId and reason: an applied voucher no longer qualifies),"
                    + " ORDER_ADDRESS_NOT_FOUND or IDEMPOTENCY_KEY_PAYLOAD_MISMATCH",
            content = @Content)
    @ApiResponse(responseCode = "429", description = "RATE_LIMITED", content = @Content)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CheckoutResponse checkout(@Valid @RequestBody CheckoutRequest request, IdempotentRequest key) {
        return CheckoutResponse.from(
                checkouts.checkoutCod(currentUser.id(), new AddressId(request.addressId()), key, buyNow(request)),
                imageUrls);
    }

    @ApiResponse(responseCode = "200", description = "What the buy now would cost, with flags instead of refusals")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(responseCode = "404", description = "PROMOTION_VOUCHER_NOT_FOUND", content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "ORDER_OWN_PRODUCT or ORDER_ITEMS_UNAVAILABLE (an unknown Variant, or a Product or Shop"
                    + " that is not visible: items[] lists only variantId and reason)",
            content = @Content)
    @GetMapping("/buy-now-quote")
    BuyNowQuoteResponse buyNowQuote(
            @RequestParam UUID variantId,
            @RequestParam @Min(1) int quantity,
            @RequestParam(required = false) @Nullable UUID shopVoucherId,
            @RequestParam(required = false) @Nullable UUID platformVoucherId) {
        return BuyNowQuoteResponse.from(
                quotes.quote(currentUser.id(), variantId, quantity, shopVoucherId, platformVoucherId), imageUrls);
    }

    private static @Nullable BuyNow buyNow(CheckoutRequest request) {
        CheckoutRequest.BuyNow b = request.buyNow();
        return b == null ? null : new BuyNow(b.variantId(), b.quantity(), b.shopVoucherId(), b.platformVoucherId());
    }
}
