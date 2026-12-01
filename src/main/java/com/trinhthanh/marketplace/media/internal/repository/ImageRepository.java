package com.trinhthanh.marketplace.media.internal.repository;

import com.trinhthanh.marketplace.media.internal.entity.Image;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Images. */
public interface ImageRepository extends JpaRepository<Image, UUID> {}
