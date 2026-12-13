//package com.saksham.Billing.service.impl;
//
//import com.saksham.Billing.entity.OrderEntity;
//import com.saksham.Billing.entity.OrderItemEntity;
//import com.saksham.Billing.io.*;
//import com.saksham.Billing.repository.OrderEntityRepository;
//import com.saksham.Billing.service.OrderService;
//import lombok.RequiredArgsConstructor;
//import org.springframework.data.domain.PageRequest;
//import org.springframework.data.domain.Pageable;
//import org.springframework.stereotype.Service;
//
//
//import java.time.LocalDate;
//import java.util.List;
//import java.util.stream.Collectors;
//
//@Service
//@RequiredArgsConstructor
//public class OrderServiceimpl implements OrderService {
//    private final OrderEntityRepository orderEntityRepository;
//
//    @Override
//    public OrderResponse createOrder(OrderRequest request) {
//        OrderEntity newOrder = convertToOrderEntity(request);
//
//        PaymentDetails paymentDetails = new PaymentDetails();
//        paymentDetails.setStatus(newOrder.getPaymentMethod() == PaymentMethod.CASH ?
//                PaymentDetails.PaymentStatus.COMPLETED : PaymentDetails.PaymentStatus.PENDING);
//
//        newOrder.setPaymentDetails(paymentDetails);
//
//        List<OrderItemEntity> orderItems = request.getCartItems().stream()
//                .map(this::convertToOrderItemEntity)
//                .collect(Collectors.toList());
//
//        newOrder.setItems(orderItems);
//
//        newOrder = orderEntityRepository.save(newOrder);
//        return convertToResponse(newOrder);
//    }
//
//    private OrderResponse convertToResponse(OrderEntity newOrder) {
//        return OrderResponse.builder()
//                .orderId(newOrder.getOrderId())
//                .customerName(newOrder.getCustomerName())
//                .phoneNumber(newOrder.getPhoneNumber())
//                .subtotal(newOrder.getSubtotal())
//                .tax(newOrder.getTax())
//                .grandTotal(newOrder.getGrandTotal())
//                .paymentMethod(newOrder.getPaymentMethod())
//                .items(newOrder.getItems().stream()
//                        .map(this::convertToItemResponse)
//                        .collect(Collectors.toList()))
//                .paymentDetails(newOrder.getPaymentDetails())
//                .createdAt(newOrder.getCreatedAt())
//                .build();
//    }
//
//    private OrderResponse.OrderItemResponse convertToItemResponse(OrderItemEntity orderItemEntity) {
//        return OrderResponse.OrderItemResponse.builder()
//                .itemId(orderItemEntity.getItemId())
//                .name(orderItemEntity.getName())
//                .price(orderItemEntity.getPrice())
//                .quantity(orderItemEntity.getQuantity())
//                .build();
//    }
//
//    private OrderEntity convertToOrderEntity(OrderRequest request) {
//        return OrderEntity.builder()
//                .customerName(request.getCustomerName())
//                .phoneNumber(request.getPhoneNumber())
//                .subtotal(request.getSubtotal())
//                .tax(request.getTax())
//                .grandTotal(request.getGrandTotal())
//                .paymentMethod(PaymentMethod.valueOf(request.getPaymentMethod()))
//                .build();
//    }
//
//    private OrderItemEntity convertToOrderItemEntity(OrderRequest.OrderItemRequest orderItemRequest) {
//        return OrderItemEntity.builder()
//                .itemId(orderItemRequest.getItemId())
//                .name(orderItemRequest.getName())
//                .price(orderItemRequest.getPrice())
//                .quantity(orderItemRequest.getQuantity())
//                .build();
//    }
//
//    @Override
//    public void deleteOrder(String orderId) {
//        OrderEntity existingOrder = orderEntityRepository.findByOrderId(orderId)
//                .orElseThrow(()->new RuntimeException("Order not found"));
//
//        orderEntityRepository.delete(existingOrder);
//    }
//
//    @Override
//    public List<OrderResponse> getLatestOrders() {
//        return orderEntityRepository.findAllByOrderByCreatedAtDesc()
//                .stream()
//                .map(this::convertToResponse)
//                .collect(Collectors.toList());
//    }
//
//    @Override
//    public OrderResponse verifyPayment(PaymentVerificationRequest request) {
//        OrderEntity existingOrder = orderEntityRepository.findByOrderId(request.getOrderId())
//                .orElseThrow(()->new RuntimeException("Order not found"));
//
//        if(!verifyRazorpaySignature(request.getRazorpayOrderId(),request.getRazorpayPaymentId(),request.getRazorpaySignature())){
//            throw new RuntimeException("IPayment Verification Failed");
//        }
//        PaymentDetails paymentDetails = existingOrder.getPaymentDetails();
//        paymentDetails.setRazorpayOrderId(request.getRazorpayOrderId());
//        paymentDetails.setRazorpayPaymentId(request.getRazorpayPaymentId());
//        paymentDetails.setRazorpaySignature(request.getRazorpaySignature());
//        paymentDetails.setStatus(PaymentDetails.PaymentStatus.COMPLETED);
//
//        orderEntityRepository.save(existingOrder);
//        return convertToResponse(existingOrder);
//    }
//
//    @Override
//    public Double sumSalesBYDate(LocalDate date) {
//        return orderEntityRepository.sumSalesByDate(date);
//    }
//
//    @Override
//    public Long countByOrderDate(LocalDate date) {
//        return orderEntityRepository.countBYOrderDate(date);
//    }
//
//    @Override
//    public List<OrderResponse> findRecentOrders() {
//        return orderEntityRepository.findRecentOrder(PageRequest.of(0, 5))
//                .stream()
//                .map(orderEntity -> convertToResponse(orderEntity)) // balanced parentheses
//                .collect(Collectors.toList());
//    }
//
//
//    private boolean verifyRazorpaySignature(String razorpayOrderId, String razorpayPaymentId, String razorpaySignature) {
//        return true;
//    }
//}
package com.saksham.Billing.service.impl;

import com.saksham.Billing.entity.OrderEntity;
import com.saksham.Billing.entity.OrderItemEntity;
import com.saksham.Billing.io.*;
import com.saksham.Billing.repository.OrderEntityRepository;
import com.saksham.Billing.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderServiceimpl implements OrderService {
    private static final int MAX_PAGE_SIZE = 100;

    private final OrderEntityRepository orderEntityRepository;

    @Override
    public OrderResponse createOrder(OrderRequest request) {
        OrderEntity newOrder = convertToOrderEntity(request);

        PaymentDetails paymentDetails = new PaymentDetails();
        paymentDetails.setStatus(newOrder.getPaymentMethod() == PaymentMethod.CASH ?
                PaymentDetails.PaymentStatus.COMPLETED : PaymentDetails.PaymentStatus.PENDING);

        newOrder.setPaymentDetails(paymentDetails);

        List<OrderItemEntity> orderItems = request.getCartItems().stream()
                .map(this::convertToOrderItemEntity)
                .collect(Collectors.toList());

        newOrder.setItems(orderItems);

        newOrder = orderEntityRepository.save(newOrder);
        return convertToResponse(newOrder);
    }

    private OrderResponse convertToResponse(OrderEntity newOrder) {
        return OrderResponse.builder()
                .orderId(newOrder.getOrderId())
                .customerName(newOrder.getCustomerName())
                .phoneNumber(newOrder.getPhoneNumber())
                .subtotal(newOrder.getSubtotal())
                .tax(newOrder.getTax())
                .grandTotal(newOrder.getGrandTotal())
                .paymentMethod(newOrder.getPaymentMethod())
                .items(newOrder.getItems().stream()
                        .map(this::convertToItemResponse)
                        .collect(Collectors.toList()))
                .paymentDetails(newOrder.getPaymentDetails())
                .createdAt(newOrder.getCreatedAt())
                .build();
    }

    private OrderResponse.OrderItemResponse convertToItemResponse(OrderItemEntity orderItemEntity) {
        return OrderResponse.OrderItemResponse.builder()
                .itemId(orderItemEntity.getItemId())
                .name(orderItemEntity.getName())
                .price(orderItemEntity.getPrice())
                .quantity(orderItemEntity.getQuantity())
                .build();
    }

    private OrderEntity convertToOrderEntity(OrderRequest request) {
        return OrderEntity.builder()
                .customerName(request.getCustomerName())
                .phoneNumber(request.getPhoneNumber())
                .subtotal(request.getSubtotal())
                .tax(request.getTax())
                .grandTotal(request.getGrandTotal())
                .paymentMethod(PaymentMethod.valueOf(request.getPaymentMethod()))
                .build();
    }

    private OrderItemEntity convertToOrderItemEntity(OrderRequest.OrderItemRequest orderItemRequest) {
        return OrderItemEntity.builder()
                .itemId(orderItemRequest.getItemId())
                .name(orderItemRequest.getName())
                .price(orderItemRequest.getPrice())
                .quantity(orderItemRequest.getQuantity())
                .build();
    }

    @Override
    public void deleteOrder(String orderId) {
        OrderEntity existingOrder = orderEntityRepository.findByOrderId(orderId)
                .orElseThrow(()->new RuntimeException("Order not found"));

        orderEntityRepository.delete(existingOrder);
    }

    @Override
    public List<OrderResponse> getLatestOrders() {
        return orderEntityRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::convertToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getOrders(int page, int size, String search) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        // 'id' is a tie-breaker so orders with the same timestamp never repeat or vanish between pages
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt", "id"));

        Page<OrderEntity> result;
        if (search == null || search.isBlank()) {
            result = orderEntityRepository.findAll(pageable);
        } else {
            result = orderEntityRepository.search("%" + search.trim().toLowerCase() + "%", pageable);
        }

        return PageResponse.<OrderResponse>builder()
                .content(result.getContent().stream()
                        .map(this::convertToResponse)
                        .collect(Collectors.toList()))
                .page(result.getNumber())
                .size(result.getSize())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .first(result.isFirst())
                .last(result.isLast())
                .build();
    }

    @Override
    public OrderResponse verifyPayment(PaymentVerificationRequest request) {
        OrderEntity existingOrder = orderEntityRepository.findByOrderId(request.getOrderId())
                .orElseThrow(()->new RuntimeException("Order not found"));

        if(!verifyRazorpaySignature(request.getRazorpayOrderId(),request.getRazorpayPaymentId(),request.getRazorpaySignature())){
            throw new RuntimeException("IPayment Verification Failed");
        }
        PaymentDetails paymentDetails = existingOrder.getPaymentDetails();
        paymentDetails.setRazorpayOrderId(request.getRazorpayOrderId());
        paymentDetails.setRazorpayPaymentId(request.getRazorpayPaymentId());
        paymentDetails.setRazorpaySignature(request.getRazorpaySignature());
        paymentDetails.setStatus(PaymentDetails.PaymentStatus.COMPLETED);

        orderEntityRepository.save(existingOrder);
        return convertToResponse(existingOrder);
    }

    @Override
    public Double sumSalesBYDate(LocalDate date) {
        return orderEntityRepository.sumSalesByDate(date);
    }

    @Override
    public Long countByOrderDate(LocalDate date) {
        return orderEntityRepository.countBYOrderDate(date);
    }

    @Override
    public List<OrderResponse> findRecentOrders() {
        return orderEntityRepository.findRecentOrder(PageRequest.of(0, 5))
                .stream()
                .map(orderEntity -> convertToResponse(orderEntity)) // balanced parentheses
                .collect(Collectors.toList());
    }


    private boolean verifyRazorpaySignature(String razorpayOrderId, String razorpayPaymentId, String razorpaySignature) {
        return true;
    }
}
