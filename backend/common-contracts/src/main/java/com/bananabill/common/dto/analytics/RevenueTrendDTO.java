package com.bananabill.common.dto.analytics;

import java.math.BigDecimal;

public record RevenueTrendDTO(
        String period,
        BigDecimal totalRevenue,
        long billCount,
        BigDecimal totalWeight) {
}
