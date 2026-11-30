package com.trinhthanh.marketplace.user.internal.web.buyer;

import com.trinhthanh.marketplace.shared.security.CurrentUser;
import com.trinhthanh.marketplace.user.internal.service.AddressQueryService;
import com.trinhthanh.marketplace.user.internal.service.AddressService;
import com.trinhthanh.marketplace.user.internal.service.AddressView;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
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

    @GetMapping
    List<AddressResponse> list() {
        return queries.list(currentUser.id()).stream()
                .map(AddressController::response)
                .toList();
    }

    @PostMapping
    ResponseEntity<AddressResponse> create(@Valid @RequestBody AddressRequest request) {
        AddressView created =
                addresses.create(currentUser.id(), request.recipientName(), request.phone(), request.line());
        return ResponseEntity.created(URI.create("/api/v1/me/addresses/" + created.id()))
                .body(response(created));
    }

    private static AddressResponse response(AddressView view) {
        return new AddressResponse(view.id(), view.recipientName(), view.phone(), view.line(), view.isDefault());
    }
}
