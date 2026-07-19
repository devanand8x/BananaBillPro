package com.bananabill.consumer;

import com.bananabill.common.config.RabbitMQConfig;
import com.bananabill.common.event.FarmerDeletedEvent;
import com.bananabill.service.BillService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

/**
 * Handles farmer.deleted events in billing-service.
 *
 * When a farmer is soft-deleted, their existing bills must be marked
 * as belonging to an inactive farmer. This enables:
 * - Reports: bills still show in history but flag farmer as deleted
 * - Validation: new bills cannot be created for deleted farmers
 * - Audit: full traceability of who deleted the farmer and when
 *
 * This is NOT a hard delete — bills are never removed.
 */
@Service
@RequiredArgsConstructor
public class FarmerDeletedEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(FarmerDeletedEventConsumer.class);

    private final BillService billService;

    @RabbitListener(queues = RabbitMQConfig.QUEUE_FARMER_DELETED)
    public void onFarmerDeleted(FarmerDeletedEvent event) {
        log.info("Received farmer.deleted event | farmerId={} traceId={}",
                event.getFarmerId(), event.getTraceId());
        try {
            int updatedCount = billService.markBillsAsOrphaned(event.getFarmerId());
            log.info("Marked {} bills as orphaned for deleted farmerId={} | traceId={}",
                    updatedCount, event.getFarmerId(), event.getTraceId());
        } catch (Exception e) {
            log.error("Failed to mark bills as orphaned for farmerId={} | traceId={} | reason={}",
                    event.getFarmerId(), event.getTraceId(), e.getMessage());
            // Re-throw so Spring AMQP retry kicks in
            throw e;
        }
    }
}
