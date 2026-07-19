package com.bananabill.service;

import com.bananabill.common.config.CacheConfig;
import com.bananabill.common.dto.analytics.FarmerRankingDTO;
import com.bananabill.common.dto.analytics.PaymentAgingDTO;
import com.bananabill.common.dto.analytics.RevenueTrendDTO;
import com.bananabill.repository.AnalyticsRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Analytics Service — cached aggregation queries.
 *
 * <p>All queries use @Cacheable to avoid re-running expensive
 * MongoDB aggregation pipelines on every request.
 * Cache is evicted when new bills are created (via BillCreatedEventConsumer).</p>
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private static final Logger logger = LoggerFactory.getLogger(AnalyticsService.class);

    private final AnalyticsRepository analyticsRepository;

    /**
     * Revenue trend aggregation — cached for 10 minutes.
     * Key includes date range + interval for proper cache partitioning.
     */
    @Cacheable(value = CacheConfig.BILL_STATS,
               key = "'revTrend-' + #start.toLocalDate() + '-' + #end.toLocalDate() + '-' + #interval")
    public List<RevenueTrendDTO> getRevenueTrend(LocalDateTime start, LocalDateTime end, String interval) {
        logger.info("Cache MISS: computing revenue trend {} to {} ({})", start.toLocalDate(), end.toLocalDate(), interval);
        return analyticsRepository.getRevenueTrend(start, end, interval);
    }

    /**
     * Top farmers ranking — cached for 10 minutes.
     */
    @Cacheable(value = CacheConfig.BILL_STATS,
               key = "'topFarmers-' + #start.toLocalDate() + '-' + #end.toLocalDate() + '-' + #limit")
    public List<FarmerRankingDTO> getTopFarmers(LocalDateTime start, LocalDateTime end, int limit) {
        logger.info("Cache MISS: computing top {} farmers {} to {}", limit, start.toLocalDate(), end.toLocalDate());
        return analyticsRepository.getTopFarmers(start, end, limit);
    }

    /**
     * Payment aging buckets — cached for 10 minutes.
     * No date params needed (aging is always "from today").
     */
    @Cacheable(value = CacheConfig.BILL_STATS, key = "'paymentAging'")
    public List<PaymentAgingDTO> getPaymentAging() {
        logger.info("Cache MISS: computing payment aging");
        return analyticsRepository.getPaymentAging();
    }
}
