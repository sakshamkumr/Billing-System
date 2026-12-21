package com.saksham.Billing.scheduler;

import com.saksham.Billing.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Online orders whose payment was started but never completed would stay PENDING forever.
 * Every few minutes this job marks the old ones as FAILED. They are kept as records, not deleted.
 * Settings: billing.pending-order-minutes (default 30), billing.pending-order-cleanup-ms (default 5 minutes).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PendingOrderCleanupJob {

    private final OrderService orderService;

    @Scheduled(
            initialDelayString = "${billing.pending-order-cleanup-ms:300000}",
            fixedDelayString = "${billing.pending-order-cleanup-ms:300000}")
    public void expireAbandonedPayments() {
        try {
            orderService.expireStalePendingOrders();
        } catch (Exception e) {
            // never let a cleanup problem stop the schedule
            log.error("Cleanup of unpaid orders failed", e);
        }
    }
}
