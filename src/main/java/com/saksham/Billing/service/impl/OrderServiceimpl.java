package com.saksham.Billing.service.impl;

import com.razorpay.RazorpayException;
import com.saksham.Billing.entity.ItemEntity;
import com.saksham.Billing.entity.OrderEntity;
import com.saksham.Billing.entity.OrderItemEntity;
import com.saksham.Billing.io.*;
import com.saksham.Billing.repository.ItemRepository;
import com.saksham.Billing.repository.OrderEntityRepository;
import com.saksham.Billing.service.OrderService;
import com.saksham.Billing.service.RazorpayService;
import com.saksham.Billing.util.OrderPricing;
import com.saksham.Billing.util.OrderStatusRules;
import com.saksham.Billing.util.RazorpaySignatureVerifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;


import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceimpl implements OrderService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_CART_LINES = 100;
    private static final int MAX_QUANTITY_PER_ITEM = 1000;

    private final OrderEntityRepository orderEntityRepository;
    private final ItemRepository itemRepository;
    private final RazorpayService razorpayService;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    // Tax as a fraction (0.01 = 1%). Change it with billing.tax-rate in application.properties.
    @Value("${billing.tax-rate:0.01}")
    private BigDecimal taxRate;

    // Paid orders are records of money received: by default even an admin cannot delete them.
    // Set billing.allow-delete-paid-orders=true only on a test machine.
    @Value("${billing.allow-delete-paid-orders:false}")
    private boolean allowDeletePaidOrders;

    // An unpaid UPI order older than this is marked FAILED by the cleanup job
    @Value("${billing.pending-order-minutes:30}")
    private int pendingOrderMinutes;

    @Override
    @Transactional
    public OrderResponse createOrder(OrderRequest request) {
        if (request == null) {
            throw badRequest("Order details are missing");
        }
        String customerName = request.getCustomerName() == null ? "" : request.getCustomerName().trim();
        String phoneNumber = request.getPhoneNumber() == null ? "" : request.getPhoneNumber().trim();
        if (customerName.isEmpty() || customerName.length() > 100) {
            throw badRequest("Customer name is required (up to 100 characters)");
        }
        if (phoneNumber.isEmpty() || phoneNumber.length() > 20) {
            throw badRequest("Phone number is required (up to 20 characters)");
        }
        PaymentMethod paymentMethod = parsePaymentMethod(request.getPaymentMethod());

        List<OrderRequest.OrderItemRequest> cartLines = request.getCartItems();
        if (cartLines == null || cartLines.isEmpty()) {
            throw badRequest("The cart is empty");
        }
        if (cartLines.size() > MAX_CART_LINES) {
            throw badRequest("Too many items in one order (maximum " + MAX_CART_LINES + ")");
        }

        // Merge repeated lines of the same item and check every quantity
        Map<String, Integer> quantities = new LinkedHashMap<>();
        for (OrderRequest.OrderItemRequest line : cartLines) {
            if (line == null || line.getItemId() == null || line.getItemId().isBlank()) {
                throw badRequest("Every cart line needs an itemId");
            }
            if (line.getQuantity() == null || line.getQuantity() < 1 || line.getQuantity() > MAX_QUANTITY_PER_ITEM) {
                throw badRequest("Quantity must be between 1 and " + MAX_QUANTITY_PER_ITEM);
            }
            int merged = quantities.merge(line.getItemId().trim(), line.getQuantity(), Integer::sum);
            if (merged > MAX_QUANTITY_PER_ITEM) {
                throw badRequest("Quantity per item cannot exceed " + MAX_QUANTITY_PER_ITEM);
            }
        }

        // Prices come from the database, never from the browser
        Map<String, ItemEntity> itemsById = new LinkedHashMap<>();
        for (ItemEntity item : itemRepository.findByItemIdIn(quantities.keySet())) {
            itemsById.put(item.getItemId(), item);
        }
        if (quantities.keySet().stream().anyMatch(id -> !itemsById.containsKey(id))) {
            throw badRequest("Some items are no longer available. Please refresh and try again.");
        }

        List<OrderItemEntity> orderItems = new ArrayList<>();
        List<OrderPricing.Line> pricingLines = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : quantities.entrySet()) {
            ItemEntity item = itemsById.get(entry.getKey());
            BigDecimal price = item.getPrice();
            if (price == null || price.signum() < 0) {
                throw badRequest("Item '" + item.getName() + "' has no valid price");
            }
            pricingLines.add(new OrderPricing.Line(price, entry.getValue()));
            orderItems.add(OrderItemEntity.builder()
                    .itemId(item.getItemId())
                    .name(item.getName())
                    .price(price.doubleValue())
                    .quantity(entry.getValue())
                    .build());
        }
        OrderPricing.Totals totals = OrderPricing.compute(pricingLines, taxRate);

        OrderEntity newOrder = OrderEntity.builder()
                .customerName(customerName)
                .phoneNumber(phoneNumber)
                .subtotal(totals.subtotal().doubleValue())
                .tax(totals.tax().doubleValue())
                .grandTotal(totals.grandTotal().doubleValue())
                .paymentMethod(paymentMethod)
                .build();

        PaymentDetails paymentDetails = new PaymentDetails();
        paymentDetails.setStatus(paymentMethod == PaymentMethod.CASH ?
                PaymentDetails.PaymentStatus.COMPLETED : PaymentDetails.PaymentStatus.PENDING);
        newOrder.setPaymentDetails(paymentDetails);
        newOrder.setItems(orderItems);

        newOrder = orderEntityRepository.save(newOrder);
        return convertToResponse(newOrder);
    }

    // Creates the Razorpay order for one of OUR orders. The amount is read from the stored order,
    // so the browser cannot choose what it pays; the Razorpay order id is remembered on our order.
    @Override
    public RazorpayOrderResponse startOnlinePayment(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            throw badRequest("orderId is required");
        }
        OrderEntity order = orderEntityRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getPaymentMethod() != PaymentMethod.UPI) {
            throw badRequest("This order is not an online (UPI) order");
        }
        PaymentDetails paymentDetails = order.getPaymentDetails();
        if (paymentDetails != null && paymentDetails.getStatus() == PaymentDetails.PaymentStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order is already paid");
        }
        long amountInPaise = OrderPricing.toPaise(BigDecimal.valueOf(order.getGrandTotal()));
        if (amountInPaise <= 0) {
            throw badRequest("Order total must be greater than zero");
        }

        RazorpayOrderResponse razorpayOrder;
        try {
            razorpayOrder = razorpayService.createOrder(amountInPaise, "INR", order.getOrderId());
        } catch (RazorpayException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment gateway error. Please try again.", e);
        }

        if (paymentDetails == null) {
            paymentDetails = new PaymentDetails();
            paymentDetails.setStatus(PaymentDetails.PaymentStatus.PENDING);
            order.setPaymentDetails(paymentDetails);
        }
        paymentDetails.setRazorpayOrderId(razorpayOrder.getId());
        orderEntityRepository.save(order);
        return razorpayOrder;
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

    // The customer closed the payment window or the payment failed: keep the order as a FAILED record
    // instead of deleting it. A genuine signed payment can still settle a FAILED order later (verifyPayment),
    // e.g. when the customer retries inside the Razorpay window.
    @Override
    @Transactional
    public OrderResponse markPaymentFailed(String orderId) {
        OrderEntity order = orderEntityRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!OrderStatusRules.canMarkFailed(statusOf(order))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order is already paid");
        }
        PaymentDetails paymentDetails = order.getPaymentDetails();
        if (paymentDetails == null) {
            paymentDetails = new PaymentDetails();
            order.setPaymentDetails(paymentDetails);
        }
        paymentDetails.setStatus(PaymentDetails.PaymentStatus.FAILED);
        orderEntityRepository.save(order);
        return convertToResponse(order);
    }

    // Called by the scheduled cleanup job: abandoned online payments become FAILED
    @Override
    @Transactional
    public int expireStalePendingOrders() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(pendingOrderMinutes);
        List<OrderEntity> stale = orderEntityRepository.findByPaymentMethodAndPaymentDetails_StatusAndCreatedAtBefore(
                PaymentMethod.UPI, PaymentDetails.PaymentStatus.PENDING, cutoff);
        for (OrderEntity order : stale) {
            order.getPaymentDetails().setStatus(PaymentDetails.PaymentStatus.FAILED);
        }
        orderEntityRepository.saveAll(stale);
        if (!stale.isEmpty()) {
            log.info("Marked {} unpaid UPI order(s) older than {} minutes as FAILED", stale.size(), pendingOrderMinutes);
        }
        return stale.size();
    }

    private static PaymentDetails.PaymentStatus statusOf(OrderEntity order) {
        return order.getPaymentDetails() == null ? null : order.getPaymentDetails().getStatus();
    }

    private static PaymentDetails.PaymentStatus parseStatusFilter(String value) {
        if (value == null || value.isBlank() || value.trim().equalsIgnoreCase("ALL")) {
            return null;
        }
        try {
            return PaymentDetails.PaymentStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw badRequest("Status must be ALL, PENDING, COMPLETED or FAILED");
        }
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static PaymentMethod parsePaymentMethod(String value) {
        if (value == null || value.isBlank()) {
            throw badRequest("Payment method is required (CASH or UPI)");
        }
        try {
            return PaymentMethod.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw badRequest("Payment method must be CASH or UPI");
        }
    }

    @Override
    public void deleteOrder(String orderId) {
        OrderEntity existingOrder = orderEntityRepository.findByOrderId(orderId)
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        if (!OrderStatusRules.canDelete(statusOf(existingOrder), allowDeletePaidOrders)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Paid orders cannot be deleted");
        }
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
    public PageResponse<OrderResponse> getOrders(int page, int size, String search, String status) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        // 'id' is a tie-breaker so orders with the same timestamp never repeat or vanish between pages
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt", "id"));

        PaymentDetails.PaymentStatus statusFilter = parseStatusFilter(status);
        boolean hasSearch = search != null && !search.isBlank();
        String pattern = hasSearch ? "%" + search.trim().toLowerCase() + "%" : null;

        Page<OrderEntity> result;
        if (!hasSearch && statusFilter == null) {
            result = orderEntityRepository.findAll(pageable);
        } else if (!hasSearch) {
            result = orderEntityRepository.findByPaymentDetails_Status(statusFilter, pageable);
        } else if (statusFilter == null) {
            result = orderEntityRepository.search(pattern, pageable);
        } else {
            result = orderEntityRepository.searchByStatus(pattern, statusFilter, pageable);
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
    @Transactional
    public OrderResponse verifyPayment(PaymentVerificationRequest request) {
        OrderEntity existingOrder = orderEntityRepository.findByOrderId(request.getOrderId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        PaymentDetails paymentDetails = existingOrder.getPaymentDetails();

        // Already paid: the same payment may be confirmed again (safe retry); anything else is refused
        if (paymentDetails != null && paymentDetails.getStatus() == PaymentDetails.PaymentStatus.COMPLETED) {
            if (request.getRazorpayPaymentId() != null
                    && request.getRazorpayPaymentId().equals(paymentDetails.getRazorpayPaymentId())) {
                return convertToResponse(existingOrder);
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order is already paid");
        }

        // The Razorpay order must be the one this server created for THIS order (with this order's amount)
        String startedRazorpayOrderId = paymentDetails == null ? null : paymentDetails.getRazorpayOrderId();
        if (startedRazorpayOrderId == null) {
            throw badRequest("No online payment was started for this order");
        }
        if (!startedRazorpayOrderId.equals(request.getRazorpayOrderId())) {
            throw badRequest("This payment does not belong to this order");
        }

        // Only Razorpay (and this server) can produce a valid signature, so a forged one is rejected here
        if (!RazorpaySignatureVerifier.isValid(request.getRazorpayOrderId(), request.getRazorpayPaymentId(),
                request.getRazorpaySignature(), razorpayKeySecret)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment verification failed");
        }

        // One real payment must never be used to mark two different orders as paid
        if (orderEntityRepository.existsByPaymentDetails_RazorpayPaymentId(request.getRazorpayPaymentId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment was already used for another order");
        }

        if (paymentDetails == null) {
            paymentDetails = new PaymentDetails();
            existingOrder.setPaymentDetails(paymentDetails);
        }
        paymentDetails.setRazorpayOrderId(request.getRazorpayOrderId());
        paymentDetails.setRazorpayPaymentId(request.getRazorpayPaymentId());
        paymentDetails.setRazorpaySignature(request.getRazorpaySignature());
        paymentDetails.setStatus(PaymentDetails.PaymentStatus.COMPLETED);

        orderEntityRepository.save(existingOrder);
        return convertToResponse(existingOrder);
    }

    @Override
    public Double sumSalesBYDate(LocalDate date) {
        return orderEntityRepository.sumSalesByDate(date, PaymentDetails.PaymentStatus.COMPLETED);
    }

    @Override
    public Long countByOrderDate(LocalDate date) {
        return orderEntityRepository.countBYOrderDate(date, PaymentDetails.PaymentStatus.COMPLETED);
    }

    @Override
    public List<OrderResponse> findRecentOrders() {
        return orderEntityRepository.findRecentOrder(PaymentDetails.PaymentStatus.COMPLETED, PageRequest.of(0, 5))
                .stream()
                .map(orderEntity -> convertToResponse(orderEntity)) // balanced parentheses
                .collect(Collectors.toList());
    }
}
