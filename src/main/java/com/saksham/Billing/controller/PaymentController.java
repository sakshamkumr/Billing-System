package com.saksham.Billing.controller;

import com.saksham.Billing.io.OrderResponse;
import com.saksham.Billing.io.PaymentRequest;
import com.saksham.Billing.io.PaymentVerificationRequest;
import com.saksham.Billing.io.RazorpayOrderResponse;
import com.saksham.Billing.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final OrderService orderService;

    @PostMapping("/create-order")
    @ResponseStatus(HttpStatus.CREATED)
    public RazorpayOrderResponse createRazorpayOrder(@RequestBody PaymentRequest request) {
        return orderService.startOnlinePayment(request.getOrderId());
    }

    @PostMapping("/verify")
    public OrderResponse verifyPayment(@RequestBody PaymentVerificationRequest request) {
        return orderService.verifyPayment(request);
    }


}
