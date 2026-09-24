package com.example.demo.returnrequest.repository;

import com.example.demo.returnrequest.entity.ReturnItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReturnItemRepository extends JpaRepository<ReturnItem, Long> {
    List<ReturnItem> findByReturnRequestOrderCheckoutUserIdAndReturnRequestId(
            Long userId,
            Long returnRequestId);
}
