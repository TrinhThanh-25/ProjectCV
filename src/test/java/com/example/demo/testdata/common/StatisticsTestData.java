package com.example.demo.testdata.common;

import com.example.demo.common.repository.EntityCount;
import com.example.demo.engagement.repository.RatingStatistics;

public final class StatisticsTestData {
    private StatisticsTestData() {}

    public static EntityCount entityCount(Long id, long count) {
        return new CountRow(id, count);
    }

    private record CountRow(Long id, Long count) implements EntityCount {
        public Long getId() { return id; }
        public Long getCount() { return count; }
    }

    public static RatingStatistics ratingStatistics(Long id, double rating, long count) {
        return new RatingRow(id, rating, count);
    }

    private record RatingRow(Long id, Double rating, Long count) implements RatingStatistics {
        public Long getId() { return id; }
        public Double getRating() { return rating; }
        public Long getCount() { return count; }
    }
}
