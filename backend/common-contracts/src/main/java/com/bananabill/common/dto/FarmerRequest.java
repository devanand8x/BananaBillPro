package com.bananabill.common.dto;

import com.bananabill.common.security.Sanitized;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Farmer Request DTO for creating/updating farmers
 */
public record FarmerRequest(
        @NotBlank(message = "Mobile number is required") @Size(min = 10, max = 10, message = "Mobile number must be 10 digits") String mobileNumber,

        @NotBlank(message = "Name is required") @Sanitized(message = "Farmer name contains invalid characters") String name,

        @Sanitized(message = "Address contains invalid characters or HTML") String address) {
}
