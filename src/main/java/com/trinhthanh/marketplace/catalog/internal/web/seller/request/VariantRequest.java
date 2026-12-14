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
 * Create a Variant: one value per Option, a SKU of 1–64 characters, a price above 0 in VND, an optional Image and an
 * optional On-hand quantity (default 0). The SKU is trimmed.
 */
public record VariantRequest(
        @NotNull List<@NotNull UUID> optionValueIds,
        @NotBlank @Size(max = 64) String sku,
        @NotNull Money price,
        @Nullable UUID imageId,
        @Nullable @Min(0) @Max(1_000_000) Integer onHand) {

    public VariantRequest {
        optionValueIds = optionValueIds == null ? null : List.copyOf(optionValueIds);
        sku = sku == null ? null : sku.strip();
    }

    @AssertTrue(message = "must be above 0, in VND") boolean isPriceValid() {
        return price == null || (price.amount().signum() > 0 && price.currency().equals(Money.VND));
    }

    public VariantDetails details() {
        return new VariantDetails(optionValueIds, sku, price, imageId, onHand == null ? 0 : onHand);
    }
}
