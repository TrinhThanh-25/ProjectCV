package com.example.demo.catalog.service;

import java.util.List;
import java.util.Map;

public interface ProductStatisticsService {
    Map<Long, Long> getProductCountsForShops(List<Long> shopIds);

    long getProductCountForShop(Long shopId);
}
