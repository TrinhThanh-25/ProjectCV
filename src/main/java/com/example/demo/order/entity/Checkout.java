package com.example.demo.order.entity;

import com.example.demo.order.enums.CheckoutStatus;
import com.example.demo.promotion.entity.PlatformVoucherRedemption;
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
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "checkouts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Checkout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Column(name = "placed_at", updatable = false)
    @NotNull
    @PastOrPresent
    private Instant placedAt;

    @Column(name = "payable_total")
    @NotNull
    @PositiveOrZero
    @Digits(integer = 36, fraction = 2)
    private BigDecimal payableTotal;

    @Enumerated(EnumType.STRING)
    @Column(name = "checkout_status")
    @NotNull
    @Builder.Default
    private CheckoutStatus checkoutStatus = CheckoutStatus.PENDING;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @NotNull
    private User user;

    @OneToMany(mappedBy = "checkout", fetch = FetchType.LAZY)
    @NotEmpty
    private List<Order> orders;

    @OneToOne(mappedBy = "checkout", fetch = FetchType.LAZY)
    private PlatformVoucherRedemption platformVoucherRedemption;
}
