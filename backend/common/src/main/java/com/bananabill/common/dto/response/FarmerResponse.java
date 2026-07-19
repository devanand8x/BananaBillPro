package com.bananabill.common.dto.response;

import com.bananabill.common.model.Farmer;

/**
 * Farmer Response DTO — Decoupled from the entity.
 *
 * <p>
 * Replaces direct exposure of the {@link Farmer} entity in API responses.
 * Only exposes fields that API consumers need.
 * </p>
 *
 * @param id           the farmer's database ID
 * @param name         the farmer's full name
 * @param mobileNumber the farmer's mobile number
 * @param address      the farmer's village or address
 */
public record FarmerResponse(
        String id,
        String name,
        String mobileNumber,
        String address) {

    /**
     * Factory method to convert a Farmer entity to a FarmerResponse DTO.
     *
     * @param farmer the entity to convert (must not be {@code null})
     * @return the DTO representation
     */
    public static FarmerResponse from(Farmer farmer) {
        if (farmer == null) {
            return null;
        }
        return new FarmerResponse(
                farmer.getId(),
                farmer.getName(),
                farmer.getMobileNumber(),
                farmer.getAddress());
    }
}
