package com.bananabill.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Login Request DTO
 */
public record LoginRequest(
        @NotBlank(message = "Mobile number is required") @Size(min = 10, max = 10, message = "Mobile number must be 10 digits") String mobile,

        @NotBlank(message = "Password is required") String password) {
}
