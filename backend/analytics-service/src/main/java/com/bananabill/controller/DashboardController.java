package com.bananabill.controller;

import com.bananabill.common.config.CacheConfig;
import com.bananabill.common.dto.response.ApiResponse;
import com.bananabill.common.dto.response.DashboardResponse;
import com.bananabill.common.repository.BillRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Dashboard Controller — provides real-time stats for the frontend dashboard.
 *
 * <p>Cached using BILL_STATS (10-minute TTL) to avoid hitting MongoDB
 * on every page load. Cache is automatically evicted when new bills
 * are created/updated/deleted.</p>
 */
@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private static final Logger log = LoggerFactory.getLogger(DashboardController.class);
    private final BillRepository billRepository;

    @GetMapping("/stats")
    @Cacheable(value = CacheConfig.BILL_STATS,
               key = "'dashboard-' + (#farmerId != null ? #farmerId : 'all')")
    public ResponseEntity<ApiResponse<DashboardResponse>> getDashboardStats(
            @RequestParam(required = false) String farmerId) {
        log.info("Cache MISS: computing dashboard stats for farmer: {}",
                farmerId != null ? farmerId : "ALL");

        DashboardResponse.DashboardResponseBuilder builder = DashboardResponse.builder()
                .todayBills(billRepository.countByCreatedAtAfter(java.time.LocalDate.now().atStartOfDay()))
                .totalBills(billRepository.count());

        if (farmerId != null && !farmerId.isEmpty()) {
            builder.recentBills(billRepository.findByFarmerId(farmerId, PageRequest.of(0, 10)).getContent());
        } else {
            builder.recentBills(billRepository.findAll(PageRequest.of(0, 10)).getContent());
        }

        return ResponseEntity.ok(ApiResponse.success(builder.build()));
    }
}
