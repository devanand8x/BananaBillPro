package com.bananabill.common.event;

import com.bananabill.common.dto.CreateBillRequest;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BillCreationEvent implements Serializable {
    private CreateBillRequest request;
    private String userId; // User ID to maintain context
    private String traceId; // For distributed tracing
}
