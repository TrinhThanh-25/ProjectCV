package com.example.demo.returnrequest.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.payment.dto.response.RefundResponse;
import com.example.demo.returnrequest.dto.request.ReturnRequestRequest;
import com.example.demo.returnrequest.dto.response.ReturnItemResponse;
import com.example.demo.returnrequest.dto.response.ReturnRequestResponse;
import com.example.demo.returnrequest.service.ReturnRequestService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/me/return-requests")
public class ReturnRequestController {
    private final ReturnRequestService returnRequestService;

    public ReturnRequestController(ReturnRequestService returnRequestService) {
        this.returnRequestService = returnRequestService;
    }

    @PostMapping
    public ResponseEntity<ReturnRequestResponse> createReturnRequest(
            @Valid @RequestBody ReturnRequestRequest returnRequestRequest) {
        Long userId = null;
        ReturnRequestResponse response =
                returnRequestService.createReturnRequest(userId, returnRequestRequest);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<ReturnRequestResponse>> getReturnRequests() {
        Long userId = null;
        List<ReturnRequestResponse> responses = returnRequestService.getReturnRequests(userId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{returnRequestId}")
    public ResponseEntity<ReturnRequestResponse> getReturnRequestById(
            @PathVariable Long returnRequestId) {
        Long userId = null;
        ReturnRequestResponse response =
                returnRequestService.getReturnRequestById(userId, returnRequestId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{returnRequestId}/cancel")
    public ResponseEntity<ReturnRequestResponse> cancelReturnRequest(
            @PathVariable Long returnRequestId) {
        Long userId = null;
        ReturnRequestResponse response =
                returnRequestService.cancelReturnRequest(userId, returnRequestId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{returnRequestId}/items")
    public ResponseEntity<List<ReturnItemResponse>> getReturnItems(
            @PathVariable Long returnRequestId) {
        Long userId = null;
        List<ReturnItemResponse> responses =
                returnRequestService.getReturnItems(userId, returnRequestId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{returnRequestId}/refunds")
    public ResponseEntity<List<RefundResponse>> getReturnRefunds(
            @PathVariable Long returnRequestId) {
        Long userId = null;
        List<RefundResponse> responses =
                returnRequestService.getReturnRefunds(userId, returnRequestId);
        return ResponseEntity.ok(responses);
    }
}
