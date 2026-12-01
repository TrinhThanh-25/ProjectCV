package com.trinhthanh.marketplace.user.internal.web.buyer;

import com.trinhthanh.marketplace.shared.security.CurrentUser;
import com.trinhthanh.marketplace.user.internal.service.address.AddressQueryService;
import com.trinhthanh.marketplace.user.internal.service.address.AddressService;
import com.trinhthanh.marketplace.user.internal.service.address.AddressView;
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

/** The caller's Addresses. Only the caller's own are ever reachable (security.md#authorization). */
@RestController
@RequestMapping("/api/v1/me/addresses")
class AddressController {

    private final AddressService addresses;
    private final AddressQueryService queries;
    private final CurrentUser currentUser;

    AddressController(AddressService addresses, AddressQueryService queries, CurrentUser currentUser) {
        this.addresses = addresses;
        this.queries = queries;
        this.currentUser = currentUser;
    }

    @ApiResponse(responseCode = "200", description = "The caller's Addresses, the Default address first")
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @GetMapping
    List<AddressResponse> list() {
        return queries.list(currentUser.id()).stream()
                .map(AddressResponse::from)
                .toList();
    }

    @ApiResponse(responseCode = "201", description = "The saved Address")
    @ApiResponse(responseCode = "400", description = "VALIDATION_FAILED", content = @Content)
    @ApiResponse(responseCode = "401", description = "AUTHENTICATION_REQUIRED", content = @Content)
    @PostMapping
    ResponseEntity<AddressResponse> create(@Valid @RequestBody AddressCreateRequest request) {
        AddressView created = addresses.create(currentUser.id(), request.details());
        return ResponseEntity.status(HttpStatus.CREATED).body(AddressResponse.from(created));
    }
}
