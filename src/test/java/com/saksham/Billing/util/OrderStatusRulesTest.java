package com.saksham.Billing.util;

import com.saksham.Billing.io.PaymentDetails.PaymentStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderStatusRulesTest {

    @Test
    void onlyCompletedCountsAsPaid() {
        assertTrue(OrderStatusRules.isPaid(PaymentStatus.COMPLETED));
        assertFalse(OrderStatusRules.isPaid(PaymentStatus.PENDING));
        assertFalse(OrderStatusRules.isPaid(PaymentStatus.FAILED));
        assertFalse(OrderStatusRules.isPaid(null));
    }

    @Test
    void anUnpaidOrderCanBeMarkedFailed() {
        assertTrue(OrderStatusRules.canMarkFailed(PaymentStatus.PENDING));
        assertTrue(OrderStatusRules.canMarkFailed(null));
    }

    @Test
    void markingAnAlreadyFailedOrderAgainIsAllowed() {
        assertTrue(OrderStatusRules.canMarkFailed(PaymentStatus.FAILED));
    }

    @Test
    void aPaidOrderCanNeverBeMarkedFailed() {
        assertFalse(OrderStatusRules.canMarkFailed(PaymentStatus.COMPLETED));
    }

    @Test
    void unpaidOrdersCanAlwaysBeDeleted() {
        assertTrue(OrderStatusRules.canDelete(PaymentStatus.PENDING, false));
        assertTrue(OrderStatusRules.canDelete(PaymentStatus.FAILED, false));
        assertTrue(OrderStatusRules.canDelete(null, false));
    }

    @Test
    void paidOrdersCannotBeDeletedByDefault() {
        assertFalse(OrderStatusRules.canDelete(PaymentStatus.COMPLETED, false));
    }

    @Test
    void paidOrdersCanBeDeletedOnlyWhenTheSettingIsOn() {
        assertTrue(OrderStatusRules.canDelete(PaymentStatus.COMPLETED, true));
    }
}
