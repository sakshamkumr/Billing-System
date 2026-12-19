//package com.saksham.Billing.entity;
//
//import com.saksham.Billing.io.PaymentDetails;
//import com.saksham.Billing.io.PaymentMethod;
//import jakarta.persistence.*;
//import lombok.AllArgsConstructor;
//import lombok.Builder;
//import lombok.Data;
//import lombok.NoArgsConstructor;
//
//import java.time.LocalDateTime;
//import java.util.ArrayList;
//import java.util.List;
//
//@Entity
//@Table(name = "tbl_orders")
//@Data
//@NoArgsConstructor
//@AllArgsConstructor
//@Builder
//public class OrderEntity {
//    @Id
//    @GeneratedValue(strategy = GenerationType.IDENTITY)
//    private Long id;
//    private String orderId;
//    private String customerName;
//    private String phoneNumber;
//    private Double subtotal;
//    private Double tax;
//    private Double grandTotal;
//    private LocalDateTime createdAt;
//
//    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
//    @JoinColumn(name = "order_id")
//    private List<OrderItemEntity> items =  new ArrayList<>();
//
//    @Embedded
//    private PaymentDetails paymentDetails;
//
//    @Enumerated(EnumType.STRING)
//    private PaymentMethod paymentMethod;
//
//
//    @PrePersist
//    protected  void onCreate(){
//        this.orderId = "ORD" + System.currentTimeMillis();
//        this.createdAt = LocalDateTime.now();
//    }
//
//}
package com.saksham.Billing.entity;

import com.saksham.Billing.io.PaymentDetails;
import com.saksham.Billing.io.PaymentMethod;
import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tbl_orders")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String orderId;
    private String customerName;
    private String phoneNumber;
    private Double subtotal;
    private Double tax;
    private Double grandTotal;
    private LocalDateTime createdAt;

    // Load items for up to 50 orders per query instead of one query per order (N+1 fix)
    @BatchSize(size = 50)
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "order_id")
    private List<OrderItemEntity> items =  new ArrayList<>();

    @Embedded
    private PaymentDetails paymentDetails;

    @Enumerated(EnumType.STRING)
    private PaymentMethod paymentMethod;


    @PrePersist
    protected  void onCreate(){
        this.orderId = "ORD" + System.currentTimeMillis();
        this.createdAt = LocalDateTime.now();
    }

}

