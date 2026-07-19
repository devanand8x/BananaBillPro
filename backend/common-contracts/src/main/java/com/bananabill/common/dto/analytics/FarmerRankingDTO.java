package com.bananabill.common.dto.analytics;

import java.math.BigDecimal;

public record FarmerRankingDTO(
        String farmerId,
        String farmerName,
        BigDecimal totalAmount,
        BigDecimal totalWeight,
        long billCount) {
}
