package com.example.demo.engagement.dto.response;

import java.util.*;

public record ReviewStatisticsResponse(
        long reviewCount,
        double averageRating,
        Map<Integer, Long> ratingCounts,
        long reviewsWithImagesCount,
        List<VariantCount> variants) {
    public record VariantCount(Long variantId, long reviewCount) {}
}
