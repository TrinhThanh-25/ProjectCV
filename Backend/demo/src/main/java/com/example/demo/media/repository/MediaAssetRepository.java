package com.example.demo.media.repository;

import com.example.demo.media.entity.MediaAsset;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaAssetRepository extends JpaRepository<MediaAsset, Long> {
    Optional<MediaAsset> findByUserIdAndId(Long userId, Long id);
}
