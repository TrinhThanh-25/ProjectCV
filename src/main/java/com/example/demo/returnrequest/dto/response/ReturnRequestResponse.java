package com.example.demo.returnrequest.dto.response;

import com.example.demo.returnrequest.enums.ReturnRequestStatus;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
public class ReturnRequestResponse {
    private Long id;
    private String reason;
    private ReturnRequestStatus requestStatus;
    private LocalDateTime requestedAt;
    private LocalDateTime acceptedAt;
    private Long orderId;
}
