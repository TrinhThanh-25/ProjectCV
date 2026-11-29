package com.example.demo.order.dto.request;

import com.example.demo.common.validation.FilterParameters;
import com.example.demo.order.enums.*;
import com.example.demo.payment.enums.PaymentStatus;

import jakarta.validation.constraints.Positive;

import lombok.Data;

import java.time.LocalDate;
import java.util.*;

@Data
public class OrderFilter {
    private Set<OrderStatus> status = new LinkedHashSet<>();
    private OrderTab tab;

    @org.springframework.format.annotation.DateTimeFormat(
            iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
    private LocalDate placedFrom;

    @org.springframework.format.annotation.DateTimeFormat(
            iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
    private LocalDate placedTo;

    @Positive private Long shopId;
    private PaymentStatus paymentStatus;

    public void validate() {
        FilterParameters.dates(placedFrom, placedTo);
        if (tab != null && !status.isEmpty())
            FilterParameters.fail("tab and status are mutually exclusive");
    }
}
