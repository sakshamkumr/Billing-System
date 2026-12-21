package com.saksham.Billing.util;

import com.saksham.Billing.io.PaymentDetails.PaymentStatus;

/**
 * The rules for what may happen to an order, depending on whether it has been paid.
 * A missing status counts as PENDING.
 */
public final class OrderStatusRules {

    private OrderStatusRules() {
    }

    public static boolean isPaid(PaymentStatus status) {
        return status == PaymentStatus.COMPLETED;
    }

    /** Only an unpaid order can be marked as failed; a paid order never can. Marking an already failed order again is harmless. */
    public static boolean canMarkFailed(PaymentStatus status) {
        return !isPaid(status);
    }

    /**
     * Paid orders are financial records. They can be deleted only if the owner has switched
     * billing.allow-delete-paid-orders on (meant for test data); unpaid orders can always be deleted.
     */
    public static boolean canDelete(PaymentStatus status, boolean allowDeletingPaidOrders) {
        return !isPaid(status) || allowDeletingPaidOrders;
    }
}
