package com.example.demo.order.entity;

import lombok.Getter;
import lombok.Setter;

import com.example.demo.payment.entity.Refund;
import com.example.demo.order.enums.OrderStatus;
import com.example.demo.promotion.entity.ShopVoucherRedemption;
import com.example.demo.returnrequest.entity.ReturnRequest;
import com.example.demo.shipping.entity.Shipment;
import com.example.demo.shop.entity.Shop;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "orders")
@Getter
@Setter
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number")
    private String orderNumber;

    @Column(name = "placed_at")
    private LocalDateTime placedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_status")
    private OrderStatus orderStatus;

    @Column(name = "merchandise_total")
    private BigDecimal merchandiseTotal;

    @Column(name = "discount_total")
    private BigDecimal discountTotal;

    @Column(name = "shipping_fee")
    private BigDecimal shippingFee;

    @Column(name = "payable_total")
    private BigDecimal payableTotal;

    @Column(name = "recipient_name_snapshot")
    private String recipientNameSnapshot;

    @Column(name = "recipient_phone_snapshot")
    private String recipientPhoneSnapshot;

    @Column(name = "delivery_address_snapshot")
    private String deliveryAddressSnapshot;

    @ManyToOne
    @JoinColumn(name = "checkout_id")
    private Checkout checkout;

    @ManyToOne
    @JoinColumn(name = "shop_id")
    private Shop shop;

    @OneToMany(mappedBy = "order")
    private List<OrderItem> orderItems;

    @OneToMany(mappedBy = "order")
    private List<Shipment> shipments;

    @OneToMany(mappedBy = "order")
    private List<ShopVoucherRedemption> shopVoucherRedemptions;

    @OneToMany(mappedBy = "order")
    private List<ReturnRequest> returnRequests;

    @OneToMany(mappedBy = "order")
    private List<Refund> refunds;
}
