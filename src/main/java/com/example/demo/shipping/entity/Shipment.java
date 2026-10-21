package com.example.demo.shipping.entity;

import com.example.demo.order.entity.Order;
import com.example.demo.shipping.enums.ShipmentStatus;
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
import jakarta.persistence.Table;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "shipments")
@Getter
@Setter
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Column(name = "tracking_number", unique = true)
    @NotBlank
    @Size(max = 255)
    private String trackingNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "shipment_status")
    @NotNull
    private ShipmentStatus shipmentStatus;

    @Column(name = "estimated_delivery_at")
    private LocalDateTime estimatedDeliveryAt;

    @Column(name = "shipped_at")
    @PastOrPresent
    private LocalDateTime shippedAt;

    @Column(name = "delivered_at")
    @PastOrPresent
    private LocalDateTime deliveredAt;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    @NotNull
    private Order order;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "carrier_id", nullable = false)
    @NotNull
    private Carrier carrier;

    @OneToMany(mappedBy = "shipment", fetch = FetchType.LAZY)
    @NotEmpty
    private List<ShipmentItem> shipmentItems;

    @OneToMany(mappedBy = "shipment", fetch = FetchType.LAZY)
    private List<ShipmentTrackingEvent> trackingEvents;

    @JsonIgnore
    @AssertTrue(message = "Delivered-at must not precede shipped-at")
    public boolean isDeliveryTimelineValid() {
        return shippedAt == null || deliveredAt == null || !deliveredAt.isBefore(shippedAt);
    }
}
