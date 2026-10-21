package com.example.demo.shipping.entity;

import com.example.demo.shipping.enums.ShipmentStatus;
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
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "shipment_tracking_events")
@Getter
@Setter
public class ShipmentTrackingEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Positive
    private Long id;

    @Column(name = "provider_event_id")
    @Size(max = 255)
    private String providerEventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    @NotNull
    private ShipmentStatus status;

    @Column(name = "title")
    @NotBlank
    @Size(max = 255)
    private String title;

    @Column(name = "description")
    @Size(max = 255)
    private String description;

    @Column(name = "location")
    @Size(max = 255)
    private String location;

    @Column(name = "occurred_at")
    @NotNull
    @PastOrPresent
    private LocalDateTime occurredAt;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "shipment_id", nullable = false)
    @NotNull
    private Shipment shipment;
}
