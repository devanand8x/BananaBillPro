package com.bananabill.common.dto.analytics;

import java.math.BigDecimal;

public record PaymentAgingDTO(
        String status,
        BigDecimal totalAmount,
        long count,
        double averageDaysOutstanding) {
}
