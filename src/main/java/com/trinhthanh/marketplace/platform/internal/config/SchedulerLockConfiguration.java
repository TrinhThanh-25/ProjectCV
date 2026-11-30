package com.trinhthanh.marketplace.platform.internal.config;

import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Scheduled jobs run under a Postgres lock (concurrency.md#scheduled-jobs). A job takes the lock with
 * {@code @SchedulerLock}. The lock itself is {@code PostgresLockProvider} in {@code internal.repository}, because only
 * that package may touch the {@code DataSource} (architecture rule 17).
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT30M")
class SchedulerLockConfiguration {}
