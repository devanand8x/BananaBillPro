package com.bananabill.repository;

import com.bananabill.common.dto.analytics.FarmerRankingDTO;
import com.bananabill.common.dto.analytics.PaymentAgingDTO;
import com.bananabill.common.dto.analytics.RevenueTrendDTO;
import java.time.LocalDateTime;
import java.util.List;

public interface AnalyticsRepository {
    List<RevenueTrendDTO> getRevenueTrend(LocalDateTime start, LocalDateTime end, String interval);

    List<FarmerRankingDTO> getTopFarmers(LocalDateTime start, LocalDateTime end, int limit);

    List<PaymentAgingDTO> getPaymentAging();
}
