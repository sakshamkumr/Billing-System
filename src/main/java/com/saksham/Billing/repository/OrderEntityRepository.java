//package com.saksham.Billing.repository;
//
//import com.saksham.Billing.entity.OrderEntity;
//import org.springframework.data.domain.Pageable;
//import org.springframework.data.jpa.repository.JpaRepository;
//import org.springframework.data.jpa.repository.Query;
//import org.springframework.data.repository.query.Param;
//
//
//import java.time.LocalDate;
//import java.util.List;
//import java.util.Optional;
//
//public interface OrderEntityRepository extends JpaRepository<OrderEntity, Long> {
//
//    Optional<OrderEntity> findByOrderId(String orderId);
//
//    List<OrderEntity> findAllByOrderByCreatedAtDesc();
//
//    @Query("SELECT SUM(o.grandTotal) FROM OrderEntity o WHERE DATE(o.createdAt)= :date")
//    Double sumSalesByDate(@Param("date")LocalDate date);
//
//    @Query("SELECT COUNT(o) FROM OrderEntity o WHERE DATE(o.createdAt) = :date")
//    Long countBYOrderDate(@Param("date") LocalDate date);
//
//    @Query("SELECT o FROM OrderEntity o ORDER BY o.createdAt DESC")
//    List<OrderEntity> findRecentOrder(Pageable pageable );
//}
package com.saksham.Billing.repository;

import com.saksham.Billing.entity.OrderEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface OrderEntityRepository extends JpaRepository<OrderEntity, Long> {

    Optional<OrderEntity> findByOrderId(String orderId);

    List<OrderEntity> findAllByOrderByCreatedAtDesc();

    @Query("SELECT SUM(o.grandTotal) FROM OrderEntity o WHERE DATE(o.createdAt)= :date")
    Double sumSalesByDate(@Param("date")LocalDate date);

    @Query("SELECT COUNT(o) FROM OrderEntity o WHERE DATE(o.createdAt) = :date")
    Long countBYOrderDate(@Param("date") LocalDate date);

    @Query("SELECT o FROM OrderEntity o ORDER BY o.createdAt DESC")
    List<OrderEntity> findRecentOrder(Pageable pageable );

    // Paginated search used by the Orders page. 'pattern' is already lower-cased and wrapped in %...%
    @Query("SELECT o FROM OrderEntity o WHERE LOWER(o.customerName) LIKE :pattern "
            + "OR LOWER(o.phoneNumber) LIKE :pattern "
            + "OR LOWER(o.orderId) LIKE :pattern "
            + "OR o.id IN (SELECT o2.id FROM OrderEntity o2 JOIN o2.items i WHERE LOWER(i.name) LIKE :pattern)")
    Page<OrderEntity> search(@Param("pattern") String pattern, Pageable pageable);
}
