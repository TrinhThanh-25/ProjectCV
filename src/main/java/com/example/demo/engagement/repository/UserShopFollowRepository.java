package com.example.demo.engagement.repository;

import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.shop.entity.Shop;
import com.example.demo.shop.enums.ShopStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserShopFollowRepository extends JpaRepository<UserShopFollow, Long> {
    @Query(
            "SELECT userShopFollow.shop FROM UserShopFollow userShopFollow "
                    + "WHERE userShopFollow.user.id = :userId "
                    + "AND userShopFollow.shop.shopStatus = :shopStatus"
    )
    List<Shop> findFollowedShopsByUserId(
            @Param("userId") Long userId,
            @Param("shopStatus") ShopStatus shopStatus);

    Optional<UserShopFollow> findByUserIdAndShopId(Long userId, Long shopId);

    long countByShopId(Long shopId);

    long countByUserIdAndShopShopStatus(Long userId, ShopStatus shopStatus);

    boolean existsByUserIdAndShopId(Long userId, Long shopId);
}
