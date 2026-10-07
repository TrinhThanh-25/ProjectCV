package com.example.demo.shop.entity;

import java.time.LocalDateTime;
import java.util.List;

import com.example.demo.catalog.entity.Product;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.order.entity.Order;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.user.entity.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "shops")
@Getter
@Setter
public class Shop {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "shop_name")
    private String shopName;

    @Column(name = "description")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "shop_status")
    private ShopStatus shopStatus;

    @Column(name = "address")
    private String address;

    @Column(name = "join_date")
    private LocalDateTime joinDate;

    @Column(name = "profile_image_url", length = 2048)
    private String profileImageUrl;

    @OneToOne(optional = false)
    @JoinColumn(name = "owner_id", nullable = false, unique = true)
    @NotNull
    private User owner;

    @OneToMany(mappedBy = "shop")
    private List<Product> products;

    @OneToMany(mappedBy = "shop")
    private List<Order> orders;

    @OneToMany(mappedBy = "shop")
    private List<ShopVoucher> shopVouchers;

    @OneToMany(mappedBy = "shop")
    private List<UserShopFollow> followers;

}
