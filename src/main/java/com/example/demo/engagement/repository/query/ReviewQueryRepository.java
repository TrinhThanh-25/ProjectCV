package com.example.demo.engagement.repository.query;

import jakarta.persistence.*;

import org.springframework.stereotype.Repository;

@Repository
public class ReviewQueryRepository {
    @PersistenceContext private EntityManager em;

    public void validateVariant(Long productId, Long variantId) {
        if (variantId != null) {
            var ids =
                    em.createQuery(
                                    "select v.product.id from ProductVariant v where v.id=:id",
                                    Long.class)
                            .setParameter("id", variantId)
                            .getResultList();
            if (!ids.isEmpty() && !ids.getFirst().equals(productId))
                throw new com.example.demo.common.exception.FilterValidationException(
                        "variantId", "Variant does not belong to product");
        }
    }

    public com.example.demo.engagement.dto.response.ReviewStatisticsResponse statistics(
            Long productId) {

        var counts = new java.util.LinkedHashMap<Integer, Long>();
        for (int i = 1; i <= 5; i++) counts.put(i, 0L);
        var rows =
                em.createQuery(
                                "select r.rating,count(r) from Review r where"
                                        + " r.orderItem.productVariant.product.id=:id group by"
                                        + " r.rating",
                                Object[].class)
                        .setParameter("id", productId)
                        .getResultList();
        long total = 0, stars = 0;
        for (var row : rows) {
            int rating = ((Number) row[0]).intValue();
            long count = ((Number) row[1]).longValue();
            counts.put(rating, count);
            total += count;
            stars += rating * count;
        }
        long images =
                em.createQuery(
                                "select count(r) from Review r where"
                                    + " r.orderItem.productVariant.product.id=:id and r.images is"
                                    + " not empty",
                                Long.class)
                        .setParameter("id", productId)
                        .getSingleResult();
        var variants =
                em
                        .createQuery(
                                "select r.orderItem.productVariant.id,count(r) from Review r where"
                                        + " r.orderItem.productVariant.product.id=:id group by"
                                        + " r.orderItem.productVariant.id order by"
                                        + " r.orderItem.productVariant.id",
                                Object[].class)
                        .setParameter("id", productId)
                        .getResultList()
                        .stream()
                        .map(
                                x ->
                                        new com.example.demo.engagement.dto.response
                                                .ReviewStatisticsResponse.VariantCount(
                                                ((Number) x[0]).longValue(),
                                                ((Number) x[1]).longValue()))
                        .toList();
        return new com.example.demo.engagement.dto.response.ReviewStatisticsResponse(
                total, total == 0 ? 0.0 : (double) stars / total, counts, images, variants);
    }
}
