package com.example.demo.user.entity;

import com.example.demo.auth.oauth2.entity.SocialAccount;
import com.example.demo.cart.entity.Cart;
import com.example.demo.engagement.entity.Review;
import com.example.demo.engagement.entity.UserShopFollow;
import com.example.demo.engagement.entity.Wishlist;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.order.entity.Checkout;
import com.example.demo.promotion.entity.UserPlatformVoucher;
import com.example.demo.shop.entity.Shop;
import com.example.demo.user.enums.AccountStatus;
import com.example.demo.user.enums.Gender;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Version
    @Column(name = "version", nullable = false)
    @Setter(AccessLevel.NONE)
    private Long version;

    @Column(name = "display_name")
    @Size(max = 255)
    private String displayName;

    @Column(name = "username", unique = true)
    @NotBlank
    @Size(min = 3, max = 255)
    private String username;

    @Column(name = "password")
    @Size(max = 255)
    private String password;

    @Column(name = "email", unique = true)
    @Email
    @Size(max = 255)
    private String email;

    @Column(name = "phone_number")
    @Size(max = 30)
    private String phoneNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status")
    @NotNull
    private AccountStatus accountStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender")
    private Gender gender;

    @Column(name = "date_of_birth")
    @PastOrPresent
    private LocalDateTime dateOfBirth;

    @Column(name = "joined_at", updatable = false)
    @NotNull
    @PastOrPresent
    private Instant joinedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_image_id")
    private ImageUpload profileImage;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "user_roles",
        joinColumns = @JoinColumn(
            name = "user_id",
            foreignKey = @ForeignKey(options = "on delete cascade")
        ),
        inverseJoinColumns = @JoinColumn(
            name = "role_id",
            foreignKey = @ForeignKey(options = "on delete cascade")
        )
    )
    @NotEmpty
    private Set<Role> roles;

    @OneToMany(
        mappedBy = "user",
        fetch = FetchType.LAZY,
        cascade = CascadeType.REMOVE,
        orphanRemoval = true
    )
    private List<Address> addresses;

    @OneToOne(mappedBy = "owner", fetch = FetchType.LAZY)
    private Shop shop;

    @OneToOne(
        mappedBy = "user",
        fetch = FetchType.LAZY,
        cascade = CascadeType.REMOVE,
        orphanRemoval = true
    )
    private Cart cart;

    @OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
    private List<Checkout> checkouts;

    @OneToMany(
        mappedBy = "user",
        fetch = FetchType.LAZY,
        cascade = CascadeType.REMOVE,
        orphanRemoval = true
    )
    private List<UserPlatformVoucher> userPlatformVouchers;

    @OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
    private List<Review> reviews;

    @OneToMany(
        mappedBy = "user",
        fetch = FetchType.LAZY,
        cascade = CascadeType.REMOVE,
        orphanRemoval = true
    )
    private List<Wishlist> wishlistItems;

    @OneToMany(
        mappedBy = "user",
        fetch = FetchType.LAZY,
        cascade = CascadeType.REMOVE,
        orphanRemoval = true
    )
    private List<UserShopFollow> shopFollows;

    @OneToMany(
        mappedBy = "user",
        fetch = FetchType.LAZY,
        cascade = CascadeType.REMOVE,
        orphanRemoval = true
    )
    private List<SocialAccount> socialAccounts;

    @PrePersist
    public void initializeJoinedAt() {
        if (joinedAt == null) {
            joinedAt = Instant.now();
        }
    }
}
