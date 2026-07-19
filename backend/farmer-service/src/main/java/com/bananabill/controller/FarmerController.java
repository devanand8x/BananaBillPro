package com.bananabill.controller;

import com.bananabill.common.dto.FarmerRequest;
import com.bananabill.common.dto.response.ApiResponse;
import com.bananabill.common.dto.response.FarmerResponse;
import com.bananabill.common.exception.ResourceNotFoundException;
import com.bananabill.common.model.Farmer;
import com.bananabill.common.service.IFarmerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Farmer Controller — Manages farmer CRUD operations.
 *
 * <p>
 * Returns {@link FarmerResponse} DTOs (never exposes raw entities).
 * Injects {@link IFarmerService} interface (SOLID Dependency Inversion).
 * </p>
 */
@RestController
@RequestMapping("/farmers")
@RequiredArgsConstructor
public class FarmerController {

    private static final Logger logger = LoggerFactory.getLogger(FarmerController.class);
    private final IFarmerService farmerService;

    /**
     * Get farmer by mobile number.
     * GET /api/farmers/mobile/{mobile}
     */
    @GetMapping("/mobile/{mobile}")
    public ResponseEntity<ApiResponse<FarmerResponse>> getFarmerByMobile(@PathVariable String mobile) {
        logger.debug("Fetching farmer by mobile: ******{}", mobile.substring(Math.max(0, mobile.length() - 4)));

        Farmer farmer = farmerService.findByMobile(mobile);
        if (farmer == null) {
            throw new ResourceNotFoundException("Farmer", "mobile", mobile);
        }

        return ResponseEntity.ok(ApiResponse.success(FarmerResponse.from(farmer)));
    }

    /**
     * Create or update farmer (upsert by mobile number).
     * POST /api/farmers
     */
    @PostMapping
    public ResponseEntity<ApiResponse<FarmerResponse>> createOrUpdateFarmer(
            @Valid @RequestBody FarmerRequest request) {
        logger.info("Creating/updating farmer: {}", request.name());

        Farmer farmer = farmerService.upsertFarmer(request);

        return ResponseEntity.ok(ApiResponse.success("Farmer saved successfully",
                FarmerResponse.from(farmer)));
    }

    /**
     * Get all farmers for current user.
     * GET /api/farmers
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Page<FarmerResponse>>> getAllFarmers(Pageable pageable) {
        logger.debug("Fetching all farmers (Page: {}, Size: {})", pageable.getPageNumber(), pageable.getPageSize());

        Page<FarmerResponse> farmers = farmerService.getAllFarmers(pageable)
                .map(FarmerResponse::from);

        return ResponseEntity.ok(ApiResponse.success(farmers));
    }

    /**
     * Get farmer by ID.
     * GET /api/farmers/{id}
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<FarmerResponse>> getFarmerById(@PathVariable String id) {
        logger.debug("Fetching farmer by ID: {}", id);

        Farmer farmer = farmerService.getFarmerById(id);

        return ResponseEntity.ok(ApiResponse.success(FarmerResponse.from(farmer)));
    }
}
