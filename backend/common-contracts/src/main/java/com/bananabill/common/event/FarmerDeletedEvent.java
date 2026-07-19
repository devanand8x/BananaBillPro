package com.bananabill.common.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Event published when a farmer is deleted.
 * Consumed by billing-service to soft-delete/mark orphaned bills.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FarmerDeletedEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** The ID of the farmer who was deleted */
    private String farmerId;

    /** The mobile number of the deleted farmer (for logging/auditing) */
    private String farmerMobile;

    /** The user who performed the deletion */
    private String deletedByUserId;

    /** When the deletion occurred */
    private Instant deletedAt;

    /** Unique trace ID for distributed tracing */
    private String traceId;
}
