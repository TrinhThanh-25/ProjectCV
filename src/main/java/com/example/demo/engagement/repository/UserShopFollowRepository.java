package com.example.demo.engagement.repository;

import com.example.demo.common.repository.EntityCount;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserShopFollowRepository extends JpaRepository<UserShopFollow, Long> {
    @Query("SELECT f.shop.id AS id, COUNT(f) AS count FROM UserShopFollow f " +
        "WHERE f.shop.id IN :ids GROUP BY f.shop.id")
    List<EntityCount> countFollowersByShopIds(@Param("ids") List<Long> ids);

    @EntityGraph(attributePaths = "shop")
    Page<UserShopFollow> findByUserIdAndShopShopStatus(
        Long userId, ShopStatus shopStatus, Pageable pageable
    );

    Optional<UserShopFollow> findByUserIdAndShopId(Long userId, Long shopId);

    long countByUserIdAndShopShopStatus(Long userId, ShopStatus shopStatus);

    boolean existsByUserIdAndShopId(Long userId, Long shopId);
}
