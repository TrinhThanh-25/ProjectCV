package com.example.demo.shop.service;

import com.example.demo.shop.dto.request.ShopRequest;
import com.example.demo.shop.dto.response.ShopResponse;
import com.example.demo.order.dto.response.OrderResponse;
import java.util.List;

public interface ShopService {
    ShopResponse getShopById(Long userId, Long shopId);

    ShopResponse createShop(Long userId, ShopRequest shopRequest);

    ShopResponse getShopByOwnerId(Long userId);

    ShopResponse updateShop(Long userId, ShopRequest shopRequest);

    void deleteShop(Long userId);

    List<OrderResponse> getShopOrders(Long userId);

    OrderResponse getShopOrderById(Long userId, Long orderId);
}
