package com.trinhthanh.marketplace.promotion.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.promotion.internal.service.VoucherClaimService;
import com.trinhthanh.marketplace.promotion.internal.service.VoucherQueryService;
import com.trinhthanh.marketplace.promotion.internal.web.buyer.request.ClaimRequest;
import com.trinhthanh.marketplace.promotion.internal.web.buyer.response.PublicVoucherResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The Buyer's Voucher wallet and Claim. */
@RestController
@RequestMapping("/api/v1/me/voucher-wallet")
class VoucherWalletController {

    private final VoucherQueryService queries;
    private final VoucherClaimService claims;
    private final CurrentUserApi currentUser;

    VoucherWalletController(VoucherQueryService queries, VoucherClaimService claims, CurrentUserApi currentUser) {
        this.queries = queries;
        this.claims = claims;
        this.currentUser = currentUser;
    }

    @ApiResponse(responseCode = "200", description = "The wallet, soonest-ending first, unpaged")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping
    List<PublicVoucherResponse> wallet() {
        return queries.wallet(currentUser.id()).stream()
                .map(PublicVoucherResponse::from)
                .toList();
    }

    @ApiResponse(responseCode = "200", description = "Already claimed: the voucher")
    @ApiResponse(responseCode = "201", description = "A new Claim: the voucher")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @ApiResponse(
            responseCode = "404",
            description = "PROMOTION_VOUCHER_NOT_FOUND: no code-only voucher has this code",
            content = @Content)
    @ApiResponse(
            responseCode = "422",
            description = "PROMOTION_VOUCHER_NOT_ACTIVE: expired or deactivated",
            content = @Content)
    @ApiResponse(responseCode = "429", description = "RATE_LIMITED, with Retry-After", content = @Content)
    @PostMapping("/claims")
    ResponseEntity<PublicVoucherResponse> claim(@Valid @RequestBody ClaimRequest request) {
        VoucherClaimService.Claimed claimed = claims.claim(currentUser.id(), request.code());
        return ResponseEntity.status(claimed.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(PublicVoucherResponse.from(claimed.voucher()));
    }
}
