package com.trinhthanh.marketplace.catalog.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The {@code catalog} module's error codes (api.md#error-code-catalog). Never renamed or reused for another meaning. */
public enum CatalogErrorCode implements ErrorCode {
    CATALOG_PRODUCT_NOT_FOUND(404, "The Product does not exist."),
    CATALOG_CATEGORY_NOT_USABLE(422, "The Category does not exist or has sub-categories. Choose one with none."),
    CATALOG_PRODUCT_NOT_PUBLISHABLE(409, "The Product cannot be published yet."),
    CATALOG_ACTIVE_PRODUCT_NEEDS_IMAGE(422, "An active Product keeps at least one Image. Hide it first."),
    CATALOG_SKU_TAKEN(409, "Another Variant in the Shop already uses this SKU."),
    CATALOG_COMBINATION_TAKEN(409, "The Product already has a Variant with this combination of values."),
    CATALOG_COMBINATION_INVALID(
            422, "A Variant picks exactly one value of each of the Product's Options, and nothing else."),
    CATALOG_OPTIONS_LOCKED(409, "Options cannot change once the Product has a Variant."),
    CATALOG_LIMIT_EXCEEDED(422, "The Product is at its limit of Options or Variants."),
    CATALOG_OPTION_NAME_TAKEN(409, "The Product already has an Option with this name."),
    CATALOG_OPTION_VALUE_IN_USE(409, "A Variant uses this Option value, so it cannot be removed."),
    CATALOG_OPTION_VALUE_UNKNOWN(422, "A value id is not one of this Option's, or is repeated."),
    CATALOG_PRODUCT_ARCHIVED(409, "The Product is archived, so it can no longer change."),
    CATALOG_VARIANT_PUBLISHED(409, "The Product has been published, so its Variants stay. Set On-hand to 0 instead.");

    private final int httpStatus;
    private final String description;

    CatalogErrorCode(int httpStatus, String description) {
        this.httpStatus = httpStatus;
        this.description = description;
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }

    @Override
    public String description() {
        return description;
    }
}
