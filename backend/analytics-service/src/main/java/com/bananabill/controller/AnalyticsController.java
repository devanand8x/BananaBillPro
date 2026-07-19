package com.bananabill.controller;

import com.bananabill.common.dto.analytics.FarmerRankingDTO;
import com.bananabill.common.dto.analytics.PaymentAgingDTO;
import com.bananabill.common.dto.analytics.RevenueTrendDTO;
import com.bananabill.common.dto.response.ApiResponse;
import com.bananabill.service.AnalyticsService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/analytics")
@RequiredArgsConstructor
@Validated
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @GetMapping("/revenue-trend")
    public ResponseEntity<ApiResponse<List<RevenueTrendDTO>>> getRevenueTrend(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(defaultValue = "month") String interval) {

        return ResponseEntity.ok(ApiResponse.success(analyticsService.getRevenueTrend(start, end, interval)));
    }

    @GetMapping("/top-farmers")
    public ResponseEntity<ApiResponse<List<FarmerRankingDTO>>> getTopFarmers(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {

        return ResponseEntity.ok(ApiResponse.success(analyticsService.getTopFarmers(start, end, limit)));
    }

    @GetMapping("/payment-aging")
    public ResponseEntity<ApiResponse<List<PaymentAgingDTO>>> getPaymentAging() {
        return ResponseEntity.ok(ApiResponse.success(analyticsService.getPaymentAging()));
    }
}
