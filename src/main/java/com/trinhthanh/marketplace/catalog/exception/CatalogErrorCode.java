package com.trinhthanh.marketplace.catalog.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The {@code catalog} module's error codes (api.md#error-code-catalog). Never renamed or reused for another meaning. */
public enum CatalogErrorCode implements ErrorCode {
    CATALOG_PRODUCT_NOT_FOUND(404, "The Product does not exist."),
    CATALOG_CATEGORY_NOT_USABLE(422, "The Category does not exist or has sub-categories. Choose one with none.");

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
