package com.saksham.Billing.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// Switches on @Scheduled jobs (see scheduler/PendingOrderCleanupJob)
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
