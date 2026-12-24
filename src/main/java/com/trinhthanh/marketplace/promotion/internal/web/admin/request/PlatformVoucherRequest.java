package com.trinhthanh.marketplace.promotion.internal.web.admin.request;

import com.trinhthanh.marketplace.promotion.internal.service.VoucherDetails;
import com.trinhthanh.marketplace.shared.money.Money;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * Create a Platform voucher. The code is trimmed and uppercased as it comes in, then must be 4 to 20 letters or digits.
 * {@code value} is a percentage from 1 to 100, or whole dong. An absent {@code minSpend} means none.
 */
public record PlatformVoucherRequest(
        @NotNull @Pattern(regexp = "GLOBAL|CODE_ONLY", message = "must be GLOBAL or CODE_ONLY") String kind,

        @NotNull @Pattern(regexp = "[A-Z0-9]{4,20}", message = "must be 4 to 20 letters or digits") String code,

        @NotBlank @Size(max = 100) String title,

        @NotNull @Pattern(regexp = "FIXED_AMOUNT|PERCENTAGE", message = "must be FIXED_AMOUNT or PERCENTAGE") String discountType,

        @NotNull @Min(1) Long value,
        @Nullable Money minSpend,
        @Nullable Money maxDiscount,
        @Nullable @Min(1) Integer usageLimit,
        @NotNull Instant validFrom,
        @NotNull Instant validUntil) {

    public PlatformVoucherRequest {
        code = code == null ? null : code.strip().toUpperCase(Locale.ROOT);
        title = title == null ? null : title.strip();
    }

    @AssertTrue(message = "a percentage is at most 100") boolean isValueValid() {
        return VoucherTerms.valueFits(discountType, value);
    }

    @AssertTrue(message = "must be 0 or more, in VND") boolean isMinSpendValid() {
        return VoucherTerms.vnd(minSpend, true);
    }

    @AssertTrue(message = "must be above 0, in VND") boolean isMaxDiscountValid() {
        return VoucherTerms.vnd(maxDiscount, false);
    }

    @AssertTrue(message = "must be after validFrom") boolean isWindowValid() {
        return VoucherTerms.windowIsOrdered(validFrom, validUntil);
    }

    public VoucherDetails details() {
        return new VoucherDetails(
                title,
                discountType,
                BigDecimal.valueOf(value),
                (minSpend == null ? Money.zero(Money.VND) : minSpend).amount(),
                maxDiscount == null ? null : maxDiscount.amount(),
                usageLimit,
                validFrom,
                validUntil);
    }
}
