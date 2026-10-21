package com.example.demo.cart.dto.response;

import com.example.demo.promotion.dto.response.PlatformVoucherSummaryResponse;
import java.math.BigDecimal;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class CartResponse {

    private Long id;
    private List<CartShopResponse> shops;
    private PlatformVoucherSummaryResponse platformVoucher;

    private Integer selectedCount;
    private Integer totalQuantity;

    private BigDecimal merchandiseTotal;
    private BigDecimal shopDiscountTotal;
    private BigDecimal platformDiscountTotal;
    private BigDecimal discountTotal;
    private BigDecimal totalPrice;
}
