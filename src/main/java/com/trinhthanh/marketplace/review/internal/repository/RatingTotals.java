package com.trinhthanh.marketplace.review.internal.repository;

/** A Product's rating totals as one statement left them. */
public interface RatingTotals {

    long getRatingSum();

    long getRatingCount();

    long getVersion();
}
