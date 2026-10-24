package com.example.demo.shop.entity;

import com.example.demo.catalog.entity.Product;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.order.entity.Order;
import com.example.demo.promotion.entity.ShopVoucher;
import com.example.demo.shop.enums.ShopStatus;
import com.example.demo.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "shops")
@Getter
@Setter
public class Shop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Column(name = "shop_name")
    @NotBlank
    @Size(max = 255)
    private String shopName;

    @Column(name = "description")
    @Size(max = 255)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "shop_status")
    @NotNull
    private ShopStatus shopStatus;

    @Column(name = "address")
    @NotBlank
    @Size(max = 255)
    private String address;

    @Column(name = "join_date", updatable = false)
    @NotNull
    @PastOrPresent
    private Instant joinDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_image_id")
    private ImageUpload profileImage;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false, unique = true)
    @NotNull
    private User owner;

    @OneToMany(mappedBy = "shop", fetch = FetchType.LAZY)
    private List<Product> products;

    @OneToMany(mappedBy = "shop", fetch = FetchType.LAZY)
    private List<Order> orders;

    @OneToMany(mappedBy = "shop", fetch = FetchType.LAZY)
    private List<ShopVoucher> shopVouchers;

    @OneToMany(mappedBy = "shop", fetch = FetchType.LAZY)
    private List<UserShopFollow> followers;
}
