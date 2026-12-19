//package com.saksham.Billing.controller;
//
//import com.saksham.Billing.io.OrderRequest;
//import com.saksham.Billing.io.OrderResponse;
//import com.saksham.Billing.service.OrderService;
//import lombok.RequiredArgsConstructor;
//import org.springframework.http.HttpStatus;
//import org.springframework.web.bind.annotation.*;
//
//import java.util.List;
//
//@RestController
//@RequestMapping("/orders")
//@RequiredArgsConstructor
//public class OrderController {
//
//    private final OrderService orderService;
//
//    @PostMapping
//    @ResponseStatus(HttpStatus.CREATED)
//    public OrderResponse createOrder(@RequestBody OrderRequest request) {
//        return orderService.createOrder(request);
//    }
//
//    @ResponseStatus(HttpStatus.NO_CONTENT)
//    @DeleteMapping("/{orderId}")
//    public void deleteOrder(@PathVariable String orderId) {
//        orderService.deleteOrder(orderId);
//    }
//
//    @GetMapping("/latest")
//    public List<OrderResponse> getLatestOrders() {
//        return orderService.getLatestOrders();
//    }
//
//}
package com.saksham.Billing.controller;

import com.saksham.Billing.io.OrderRequest;
import com.saksham.Billing.io.OrderResponse;
import com.saksham.Billing.io.PageResponse;
import com.saksham.Billing.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse createOrder(@RequestBody OrderRequest request) {
        return orderService.createOrder(request);
    }

    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/{orderId}")
    public void deleteOrder(@PathVariable String orderId) {
        orderService.deleteOrder(orderId);
    }

    // GET /orders?page=0&size=20&search=john  (size is capped at 100 on the server)
    @GetMapping
    public PageResponse<OrderResponse> getOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search) {
        return orderService.getOrders(page, size, search);
    }

    // Kept temporarily so before/after performance can be compared; will be removed later.
    @GetMapping("/latest")
    public List<OrderResponse> getLatestOrders() {
        return orderService.getLatestOrders();
    }

}
