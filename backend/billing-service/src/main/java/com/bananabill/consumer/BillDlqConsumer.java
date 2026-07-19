package com.bananabill.consumer;

import com.bananabill.common.config.RabbitMQConfig;
import com.bananabill.common.event.BillCreationEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

/**
 * Dead Letter Queue (DLQ) consumer for failed bill creation events.
 *
 * Messages land here after exhausting all retry attempts.
 * This is the "last line of defence" — ensures zero data loss by
 * providing full observability into permanently failed bills.
 *
 * Action required: Monitor these logs and manually re-process if needed.
 */
@Service
public class BillDlqConsumer {

    private static final Logger log = LoggerFactory.getLogger(BillDlqConsumer.class);

    @RabbitListener(queues = RabbitMQConfig.QUEUE_BILL_CREATE_DLQ)
    public void consumeBillCreationDlq(BillCreationEvent event) {
        log.error("╔══════════════════════════════════════════════════╗");
        log.error("║  CRITICAL: Bill permanently failed — in DLQ!     ║");
        log.error("╚══════════════════════════════════════════════════╝");
        log.error("  traceId   = {}", event.getTraceId());
        log.error("  farmerId  = {}", event.getRequest().getFarmerId());
        log.error("  userId    = {}", event.getUserId());
        log.error("  Action: Investigate billing-service logs and manually re-process.");
        // Future: send alert to Sentry / Slack / admin notification
    }
}
