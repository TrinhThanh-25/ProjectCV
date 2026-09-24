package com.example.demo.engagement.repository;

import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.shop.entity.Shop;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserShopFollowRepository extends JpaRepository<UserShopFollow, Long> {
    @Query(
            "SELECT userShopFollow.shop FROM UserShopFollow userShopFollow "
                    + "WHERE userShopFollow.user.id = :userId"
    )
    List<Shop> findFollowedShopsByUserId(@Param("userId") Long userId);

    Optional<UserShopFollow> findByUserIdAndShopId(Long userId, Long shopId);

    long countByShopId(Long shopId);

    boolean existsByUserIdAndShopId(Long userId, Long shopId);
}
