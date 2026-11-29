package com.example.demo.engagement.repository.query;

import com.example.demo.common.validation.FilterParameters;
import com.example.demo.engagement.dto.request.ReviewFilter;
import com.example.demo.engagement.entity.Review;

import jakarta.persistence.criteria.Predicate;

import org.springframework.data.jpa.domain.Specification;

import java.util.*;

public final class ReviewSpecifications {
    private ReviewSpecifications() {}

    public static Specification<Review> scoped(Long productId, ReviewFilter f) {
        return (r, q, b) -> {
            var p = new ArrayList<Predicate>();
            p.add(
                    b.equal(
                            r.get("orderItem").get("productVariant").get("product").get("id"),
                            productId));
            if (!f.getRating().isEmpty()) p.add(r.get("rating").in(f.getRating()));
            if (f.getVariantId() != null)
                p.add(
                        b.equal(
                                r.get("orderItem").get("productVariant").get("id"),
                                f.getVariantId()));
            if (f.getHasImages() != null)
                p.add(
                        f.getHasImages()
                                ? b.isNotEmpty(r.get("images"))
                                : b.isEmpty(r.get("images")));
            var comment =
                    b.and(
                            b.isNotNull(r.get("comment")),
                            b.notEqual(
                                    b.function(
                                            "regexp_replace",
                                            String.class,
                                            r.get("comment"),
                                            b.literal("[[:space:]]"),
                                            b.literal(""),
                                            b.literal("g")),
                                    ""));
            if (f.getHasComment() != null) p.add(f.getHasComment() ? comment : b.not(comment));
            if (f.getCreatedFrom() != null)
                p.add(
                        b.greaterThanOrEqualTo(
                                r.get("createdAt"), FilterParameters.start(f.getCreatedFrom())));
            if (f.getCreatedTo() != null)
                p.add(b.lessThan(r.get("createdAt"), FilterParameters.end(f.getCreatedTo())));
            return b.and(p.toArray(Predicate[]::new));
        };
    }
}
