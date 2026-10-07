package com.example.demo.order.entity;

import lombok.Getter;
import lombok.Setter;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.engagement.entity.Review;
import com.example.demo.shipping.entity.ShipmentItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.util.List;

@Entity
@Table(name = "order_items", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"order_id", "product_variant_id"})
})
@Getter
@Setter
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_name_snapshot")
    private String productNameSnapshot;

    @Column(name = "variant_options_snapshot")
    private String variantOptionsSnapshot;

    @Column(name = "image_url_snapshot", length = 2048)
    private String imageUrlSnapshot;

    @Column(name = "unit_price_snapshot")
    private BigDecimal unitPriceSnapshot;

    @Column(name = "quantity")
    private Integer quantity;

    @Column(name = "discount_amount")
    private BigDecimal discountAmount;

    @Column(name = "line_total")
    private BigDecimal lineTotal;

    @ManyToOne(optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    @NotNull
    private Order order;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_variant_id", nullable = false)
    @NotNull
    private ProductVariant productVariant;

    @OneToMany(mappedBy = "orderItem")
    private List<ShipmentItem> shipmentItems;

    @OneToOne(mappedBy = "orderItem")
    private Review review;

}
