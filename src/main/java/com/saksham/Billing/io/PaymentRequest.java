package com.saksham.Billing.io;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PaymentRequest {

    // the amount is never sent by the browser: it is read from this order on the server
    private String orderId;
}
