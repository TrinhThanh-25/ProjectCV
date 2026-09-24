package com.example.demo.returnrequest.dto.response;

import com.example.demo.returnrequest.enums.ItemCondition;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReturnItemResponse {
    private Long id;
    private Integer quantity;
    private ItemCondition itemCondition;
    private Long returnRequestId;
    private Long orderItemId;
}
