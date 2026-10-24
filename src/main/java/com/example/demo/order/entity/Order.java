package com.example.demo.order.entity;

import com.example.demo.order.enums.OrderStatus;
import com.example.demo.payment.entity.Payment;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import com.example.demo.shipping.entity.Shipment;
import com.example.demo.shop.entity.Shop;
import com.fasterxml.jackson.annotation.JsonIgnore;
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
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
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
@Table(
    name = "orders",
    uniqueConstraints = { @UniqueConstraint(columnNames = { "checkout_id", "shop_id" }) }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Column(name = "order_number", unique = true)
    @NotBlank
    @Size(max = 255)
    private String orderNumber;

    @Column(name = "placed_at", updatable = false)
    @NotNull
    @PastOrPresent
    private Instant placedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_status")
    @NotNull
    private OrderStatus orderStatus;

    @Column(name = "merchandise_total")
    @NotNull
    @PositiveOrZero
    @Digits(integer = 36, fraction = 2)
    private BigDecimal merchandiseTotal;

    @Column(name = "discount_total")
    @NotNull
    @PositiveOrZero
    @Digits(integer = 36, fraction = 2)
    private BigDecimal discountTotal;

    @Column(name = "shipping_fee")
    @NotNull
    @PositiveOrZero
    @Digits(integer = 36, fraction = 2)
    private BigDecimal shippingFee;

    @Column(name = "payable_total")
    @NotNull
    @PositiveOrZero
    @Digits(integer = 36, fraction = 2)
    private BigDecimal payableTotal;

    @Column(name = "recipient_name_snapshot")
    @NotBlank
    @Size(max = 255)
    private String recipientNameSnapshot;

    @Column(name = "recipient_phone_snapshot")
    @NotBlank
    @Size(max = 30)
    private String recipientPhoneSnapshot;

    @Column(name = "delivery_address_snapshot")
    @NotBlank
    @Size(max = 255)
    private String deliveryAddressSnapshot;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "checkout_id", nullable = false)
    @NotNull
    private Checkout checkout;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "shop_id", nullable = false)
    @NotNull
    private Shop shop;

    @OneToMany(mappedBy = "order", fetch = FetchType.LAZY)
    @NotEmpty
    private List<OrderItem> orderItems;

    @OneToMany(mappedBy = "order", fetch = FetchType.LAZY)
    private List<Shipment> shipments;

    @OneToOne(mappedBy = "order", fetch = FetchType.LAZY)
    private ShopVoucherRedemption shopVoucherRedemption;

    @OneToMany(mappedBy = "order", fetch = FetchType.LAZY)
    private List<Payment> payments;

    @JsonIgnore
    @AssertTrue(
        message = "Discount and payable totals must remain within merchandise and shipping totals"
    )
    public boolean isTotalsValid() {
        if (
            merchandiseTotal == null ||
            discountTotal == null ||
            shippingFee == null ||
            payableTotal == null
        ) {
            return true;
        }
        BigDecimal totalBeforePlatformDiscount = merchandiseTotal
            .subtract(discountTotal)
            .add(shippingFee);
        return (
            discountTotal.compareTo(merchandiseTotal) <= 0 &&
            payableTotal.compareTo(shippingFee) >= 0 &&
            payableTotal.compareTo(totalBeforePlatformDiscount) <= 0
        );
    }
}
