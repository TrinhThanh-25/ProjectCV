package com.example.demo.engagement.entity;

import lombok.Getter;
import lombok.Setter;

import com.example.demo.shop.entity.Shop;
import com.example.demo.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_shop_follows", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"user_id", "shop_id"})
})
@Getter
@Setter
public class UserShopFollow {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "followed_at")
    private LocalDateTime followedAt;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @NotNull
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    @NotNull
    private Shop shop;
}
