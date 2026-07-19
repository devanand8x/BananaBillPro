package com.bananabill.consumer;

import com.bananabill.common.config.RabbitMQConfig;
import com.bananabill.common.event.BillCreationEvent;
import com.bananabill.common.repository.BillRepository;
import com.bananabill.service.BillService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

/**
 * RabbitMQ consumer for asynchronous bill creation events.
 *
 * Idempotency: Each event carries a unique traceId. Before processing,
 * we check if a bill with this traceId already exists in DB (stored in remark).
 * This prevents duplicate bills if the same event is redelivered by RabbitMQ
 * (e.g. after a consumer crash mid-processing).
 *
 * On failure: Spring AMQP retries (configured in RabbitMQConfig),
 * then routes to DLQ → BillDlqConsumer logs it for manual intervention.
 */
@Service
@RequiredArgsConstructor
public class BillEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(BillEventConsumer.class);

    private final BillService billService;
    private final BillRepository billRepository;

    @RabbitListener(queues = RabbitMQConfig.QUEUE_BILL_CREATE)
    public void consumeBillCreationEvent(BillCreationEvent event) {
        log.info("Processing bill creation event | traceId={} farmerId={}",
                event.getTraceId(), event.getRequest().getFarmerId());

        // Idempotency guard — skip if this event was already processed
        if (event.getTraceId() != null &&
                billRepository.existsByRemark("traceId:" + event.getTraceId())) {
            log.warn("Duplicate event skipped (already processed) | traceId={}", event.getTraceId());
            return;
        }

        try {
            billService.createBillAsync(event.getRequest(), event.getUserId(), event.getTraceId());
            log.info("Bill creation event processed successfully | traceId={}", event.getTraceId());
        } catch (Exception e) {
            log.warn("Bill creation event failed (will retry) | traceId={} reason={}",
                    event.getTraceId(), e.getMessage());
            // Re-throw so Spring AMQP retry + DLQ mechanism kicks in
            throw e;
        }
    }
}
