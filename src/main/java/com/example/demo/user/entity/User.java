package com.example.demo.user.entity;

import java.time.LocalDateTime;
import java.util.List;

import com.example.demo.cart.entity.Cart;
import com.example.demo.auth.entity.SocialAccount;
import com.example.demo.engagement.entity.Review;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.media.entity.MediaAsset;
import com.example.demo.order.entity.Checkout;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.shop.entity.Shop;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.Gender;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "display_name")
    private String displayName;

    @Column(name = "username", unique = true)
    private String username;

    @Column(name = "password")
    private String password;

    @Column(name = "email", unique = true)
    private String email;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status")
    private AccountStatus accountStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender")
    private Gender gender;

    @Column(name = "date_of_birth")
    private LocalDateTime dateOfBirth;

    @Column(name = "joined_at")
    private LocalDateTime joinedAt;

    @Column(name = "profile_image_url", length = 2048)
    private String profileImageUrl;

    @ManyToMany
    @JoinTable(name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private List<Role> roles;

    @OneToMany(mappedBy = "user")
    private List<Address> addresses;

    @OneToOne(mappedBy = "owner")
    private Shop shop;

    @OneToOne(mappedBy = "user")
    private Cart cart;

    @OneToMany(mappedBy = "user")
    private List<Checkout> checkouts;

    @OneToMany(mappedBy = "user")
    private List<UserPlatformVoucher> userPlatformVouchers;

    @OneToMany(mappedBy = "user")
    private List<Review> reviews;

    @OneToMany(mappedBy = "user")
    private List<Wishlist> wishlistItems;

    @OneToMany(mappedBy = "user")
    private List<UserShopFollow> shopFollows;

    @OneToMany(mappedBy = "user")
    private List<MediaAsset> mediaAssets;

    @OneToMany(mappedBy = "user")
    private List<SocialAccount> socialAccounts;

    @PrePersist
    public void initializeJoinedAt() {
        if (joinedAt == null) {
            joinedAt = LocalDateTime.now();
        }
    }

}
