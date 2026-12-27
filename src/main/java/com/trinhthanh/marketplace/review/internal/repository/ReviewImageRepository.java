package com.trinhthanh.marketplace.review.internal.repository;

import com.trinhthanh.marketplace.review.internal.entity.ReviewImage;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** The photos of Reviews, read for a whole page of them in one statement. */
public interface ReviewImageRepository extends JpaRepository<ReviewImage, ReviewImage.Key> {

    /** The photos of these Reviews, each Review's in order of position. */
    @Query("select i from ReviewImage i where i.id.reviewId in :reviewIds order by i.id.reviewId, i.id.position")
    List<ReviewImage> ofReviews(@Param("reviewIds") Collection<UUID> reviewIds);
}
