package com.bananabill.consumer;

import com.bananabill.common.config.RabbitMQConfig;
import com.bananabill.common.event.BillCreationEvent;
import com.bananabill.service.IReportService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

/**
 * Analytics RabbitMQ consumer — listens for bill.created events
 * and invalidates the current-month report cache.
 *
 * Why: When a new bill is created, the current-month aggregate
 * (total bills, total amount, per-farmer breakdown) immediately
 * becomes stale. Caffeine TTL is 5 minutes — without this consumer
 * the dashboard would show old totals for up to 5 minutes.
 *
 * With cache invalidation: dashboard reflects new bill within
 * the next request after the event is processed.
 *
 * Note: This consumer does NOT write to the DB — analytics-service
 * is read-only. It only evicts the in-memory Caffeine cache.
 */
@Service
@RequiredArgsConstructor
public class BillCreatedEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(BillCreatedEventConsumer.class);

    private final IReportService reportService;

    @RabbitListener(queues = RabbitMQConfig.QUEUE_BILL_CREATE)
    public void onBillCreated(BillCreationEvent event) {
        log.debug("Analytics: received bill.created event | traceId={} farmerId={}",
                event.getTraceId(), event.getRequest().getFarmerId());
        try {
            reportService.invalidateCurrentMonthCache();
            log.debug("Analytics: current-month cache invalidated | traceId={}", event.getTraceId());
        } catch (Exception e) {
            // Don't re-throw — cache invalidation failure is non-critical.
            // Reports will still serve (slightly stale) cached data.
            log.warn("Analytics: cache invalidation failed (non-critical) | traceId={} reason={}",
                    event.getTraceId(), e.getMessage());
        }
    }
}
