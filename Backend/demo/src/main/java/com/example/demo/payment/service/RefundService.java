package com.example.demo.payment.service;

import com.example.demo.payment.dto.response.RefundResponse;
import java.util.List;

public interface RefundService {
    List<RefundResponse> getOrderRefunds(Long userId, Long orderId);
}
