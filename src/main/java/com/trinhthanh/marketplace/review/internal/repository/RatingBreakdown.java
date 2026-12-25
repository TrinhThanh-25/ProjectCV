package com.trinhthanh.marketplace.review.internal.repository;

/** A Product's rating totals and its count of each star, as {@code product_rating_stats} holds them. */
public interface RatingBreakdown {

    long getRatingSum();

    long getRatingCount();

    long getStars1();

    long getStars2();

    long getStars3();

    long getStars4();

    long getStars5();
}
