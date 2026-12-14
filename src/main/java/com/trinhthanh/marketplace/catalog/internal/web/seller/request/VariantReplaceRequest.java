package com.trinhthanh.marketplace.catalog.internal.web.seller.request;

import com.trinhthanh.marketplace.catalog.internal.service.VariantDetails;
import com.trinhthanh.marketplace.shared.money.Money;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Replace a Variant: SKU, price, Image and the required On-hand quantity. The combination never changes. An omitted
 * {@code imageId} clears the Image.
 */
public record VariantReplaceRequest(
        @NotBlank @Size(max = 64) String sku,
        @NotNull Money price,
        @Nullable UUID imageId,
        @NotNull @Min(0) @Max(1_000_000) Integer onHand) {

    public VariantReplaceRequest {
        sku = sku == null ? null : sku.strip();
    }

    @AssertTrue(message = "must be above 0, in VND") boolean isPriceValid() {
        return price == null || (price.amount().signum() > 0 && price.currency().equals(Money.VND));
    }

    public VariantDetails details() {
        return new VariantDetails(List.of(), sku, price, imageId, onHand);
    }
}
