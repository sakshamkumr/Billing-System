package com.saksham.Billing.service;

import com.razorpay.RazorpayException;
import com.saksham.Billing.io.RazorpayOrderResponse;

public interface RazorpayService {

    RazorpayOrderResponse createOrder(long amountInPaise, String currency, String receipt) throws RazorpayException;


}
