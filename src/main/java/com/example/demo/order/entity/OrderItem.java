package com.example.demo.order.entity;

import com.example.demo.catalog.entity.ProductVariant;
import com.example.demo.engagement.entity.Review;
import com.example.demo.media.entity.ImageUpload;
import com.example.demo.shipping.entity.ShipmentItem;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "order_items",
    uniqueConstraints = { @UniqueConstraint(columnNames = { "order_id", "product_variant_id" }) }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Column(name = "product_name_snapshot")
    @NotBlank
    @Size(max = 255)
    private String productNameSnapshot;

    @Column(name = "variant_options_snapshot")
    @Size(max = 255)
    private String variantOptionsSnapshot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "image_id_snapshot")
    private ImageUpload imageSnapshot;

    @Column(name = "unit_price_snapshot")
    @NotNull
    @PositiveOrZero
    @Digits(integer = 36, fraction = 2)
    private BigDecimal unitPriceSnapshot;

    @Column(name = "quantity")
    @NotNull
    @Positive
    private Integer quantity;

    @Column(name = "line_total")
    @NotNull
    @PositiveOrZero
    @Digits(integer = 36, fraction = 2)
    private BigDecimal lineTotal;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    @NotNull
    private Order order;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "product_variant_id", nullable = false)
    @NotNull
    private ProductVariant productVariant;

    @OneToMany(mappedBy = "orderItem", fetch = FetchType.LAZY)
    private List<ShipmentItem> shipmentItems;

    @OneToOne(mappedBy = "orderItem", fetch = FetchType.LAZY)
    private Review review;

    @JsonIgnore
    @AssertTrue(message = "Line total must equal unit price multiplied by quantity")
    public boolean isLineTotalValid() {
        return (
            unitPriceSnapshot == null ||
            quantity == null ||
            lineTotal == null ||
            lineTotal.compareTo(unitPriceSnapshot.multiply(BigDecimal.valueOf(quantity))) == 0
        );
    }
}
