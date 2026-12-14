package com.trinhthanh.marketplace.identity.internal.web.buyer.controller;

import com.trinhthanh.marketplace.identity.api.CurrentUserApi;
import com.trinhthanh.marketplace.identity.internal.service.MeQueryService;
import com.trinhthanh.marketplace.identity.internal.web.buyer.response.MeResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The caller's User. It acts only on the caller. */
@RestController
@RequestMapping("/api/v1/me")
class MeController {

    private final MeQueryService queries;
    private final CurrentUserApi currentUser;

    MeController(MeQueryService queries, CurrentUserApi currentUser) {
        this.queries = queries;
        this.currentUser = currentUser;
    }

    @ApiResponse(responseCode = "200", description = "The caller's User")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping
    MeResponse me() {
        return MeResponse.from(queries.viewOf(currentUser.id()));
    }
}
