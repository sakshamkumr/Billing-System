package com.saksham.Billing.repository;

import com.saksham.Billing.entity.OrderEntity;
import com.saksham.Billing.io.PaymentDetails;
import com.saksham.Billing.io.PaymentMethod;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderEntityRepository extends JpaRepository<OrderEntity, Long> {

    Optional<OrderEntity> findByOrderId(String orderId);

    boolean existsByPaymentDetails_RazorpayPaymentId(String razorpayPaymentId);

    List<OrderEntity> findAllByOrderByCreatedAtDesc();

    // The dashboard counts PAID orders only: pending, failed and abandoned orders are not sales
    @Query("SELECT SUM(o.grandTotal) FROM OrderEntity o WHERE DATE(o.createdAt)= :date AND o.paymentDetails.status = :status")
    Double sumSalesByDate(@Param("date") LocalDate date, @Param("status") PaymentDetails.PaymentStatus status);

    @Query("SELECT COUNT(o) FROM OrderEntity o WHERE DATE(o.createdAt) = :date AND o.paymentDetails.status = :status")
    Long countBYOrderDate(@Param("date") LocalDate date, @Param("status") PaymentDetails.PaymentStatus status);

    @Query("SELECT o FROM OrderEntity o WHERE o.paymentDetails.status = :status ORDER BY o.createdAt DESC")
    List<OrderEntity> findRecentOrder(@Param("status") PaymentDetails.PaymentStatus status, Pageable pageable);

    // Orders page: filter by payment status (with and without a search text)
    Page<OrderEntity> findByPaymentDetails_Status(PaymentDetails.PaymentStatus status, Pageable pageable);

    @Query("SELECT o FROM OrderEntity o WHERE o.paymentDetails.status = :status AND ("
            + "LOWER(o.customerName) LIKE :pattern "
            + "OR LOWER(o.phoneNumber) LIKE :pattern "
            + "OR LOWER(o.orderId) LIKE :pattern "
            + "OR o.id IN (SELECT o2.id FROM OrderEntity o2 JOIN o2.items i WHERE LOWER(i.name) LIKE :pattern))")
    Page<OrderEntity> searchByStatus(@Param("pattern") String pattern,
                                     @Param("status") PaymentDetails.PaymentStatus status, Pageable pageable);

    // Unpaid online orders that were started before 'cutoff' (used to expire abandoned payments)
    List<OrderEntity> findByPaymentMethodAndPaymentDetails_StatusAndCreatedAtBefore(
            PaymentMethod paymentMethod, PaymentDetails.PaymentStatus status, LocalDateTime cutoff);

    // Paginated search used by the Orders page. 'pattern' is already lower-cased and wrapped in %...%
    @Query("SELECT o FROM OrderEntity o WHERE LOWER(o.customerName) LIKE :pattern "
            + "OR LOWER(o.phoneNumber) LIKE :pattern "
            + "OR LOWER(o.orderId) LIKE :pattern "
            + "OR o.id IN (SELECT o2.id FROM OrderEntity o2 JOIN o2.items i WHERE LOWER(i.name) LIKE :pattern)")
    Page<OrderEntity> search(@Param("pattern") String pattern, Pageable pageable);
}
