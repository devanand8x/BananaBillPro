package com.bananabill.common.service;

import com.bananabill.common.dto.FarmerRequest;
import com.bananabill.common.model.Farmer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Farmer Service Interface — Defines the contract for farmer management.
 *
 * <p>
 * Covers farmer lookup, creation, and updates (upsert pattern).
 * </p>
 */
public interface IFarmerService {

    /**
     * Find a farmer by mobile number.
     *
     * @param mobile the farmer's mobile number
     * @return the farmer, or {@code null} if not found
     */
    Farmer findByMobile(String mobile);

    /**
     * Create a new farmer or update an existing one (upsert by mobile number).
     *
     * @param request farmer data
     * @return the saved farmer entity
     */
    Farmer upsertFarmer(FarmerRequest request);

    /**
     * Retrieve a farmer by their database ID.
     *
     * @param id the farmer ID
     * @return the farmer
     */
    Farmer getFarmerById(String id);

    /**
     * Retrieve all farmers (Paginated).
     *
     * @param pageable pagination info
     * @return page of farmers
     */
    Page<Farmer> getAllFarmers(Pageable pageable);
}
