package com.example.demo.payment.converter;

import com.example.demo.payment.dto.request.RefundRequest;
import com.example.demo.payment.dto.response.RefundResponse;
import com.example.demo.payment.entity.Refund;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RefundConverter {

    public Refund toEntity(RefundRequest refundRequest) {
        Refund refund = new Refund();
        refund.setAmount(refundRequest.getAmount());
        refund.setReason(refundRequest.getReason());
        refund.setRefundStatus(refundRequest.getRefundStatus());
        refund.setRefundedAt(refundRequest.getRefundedAt());
        return refund;
    }

    public RefundResponse toResponse(Refund refund) {
        RefundResponse refundResponse = new RefundResponse();
        refundResponse.setId(refund.getId());
        refundResponse.setAmount(refund.getAmount());
        refundResponse.setReason(refund.getReason());
        refundResponse.setRefundStatus(refund.getRefundStatus());
        refundResponse.setRefundedAt(refund.getRefundedAt());
        refundResponse.setOrderId(refund.getOrder() == null ? null : refund.getOrder().getId());
        refundResponse.setPaymentId(refund.getPayment() == null ? null : refund.getPayment().getId());
        refundResponse.setReturnRequestId(
            refund.getReturnRequest() == null ? null : refund.getReturnRequest().getId()
        );
        return refundResponse;
    }

    public List<RefundResponse> toResponseList(List<Refund> refunds) {
        return refunds.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            RefundRequest refundRequest,
            Refund refund
    ) {
        refund.setAmount(refundRequest.getAmount());
        refund.setReason(refundRequest.getReason());
        refund.setRefundStatus(refundRequest.getRefundStatus());
        refund.setRefundedAt(refundRequest.getRefundedAt());
    }
}
