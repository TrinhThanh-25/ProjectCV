package com.trinhthanh.marketplace.promotion.exception;

import com.trinhthanh.marketplace.shared.error.ErrorCode;

/** The Promotion error codes (api.md#error-code-catalog). */
public enum PromotionErrorCode implements ErrorCode {
    PROMOTION_VOUCHER_NOT_FOUND(404, "The Voucher does not exist."),
    PROMOTION_CODE_TAKEN(409, "A Voucher with this code already exists."),
    PROMOTION_VOUCHER_DEACTIVATED(409, "The Voucher is deactivated and can no longer be edited."),
    PROMOTION_VOUCHER_NOT_ACTIVE(422, "The Voucher is expired or deactivated."),
    PROMOTION_VOUCHER_NOT_IN_WALLET(422, "The Voucher is not in your wallet."),
    PROMOTION_MIN_SPEND_NOT_MET(422, "The selected items are below the Voucher's minimum spend."),
    PROMOTION_USAGE_EXHAUSTED(422, "The Voucher has reached its usage limit."),
    PROMOTION_ALREADY_REDEEMED(422, "You have already used this Voucher."),
    PROMOTION_TERMS_LOCKED(409, "The Voucher has been used, so its money terms can no longer change."),
    PROMOTION_USAGE_LIMIT_BELOW_USED(422, "The usage limit is below the number of times the Voucher has been used.");

    private final int httpStatus;
    private final String description;

    PromotionErrorCode(int httpStatus, String description) {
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
