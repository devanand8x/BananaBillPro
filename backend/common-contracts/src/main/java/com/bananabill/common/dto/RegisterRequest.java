package com.bananabill.common.dto;

import com.bananabill.common.security.Sanitized;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Register Request DTO
 */
public record RegisterRequest(
        @NotBlank(message = "Name is required") @Sanitized(message = "User name contains invalid characters") String name,

        @NotBlank(message = "Mobile number is required") @Size(min = 10, max = 10, message = "Mobile number must be 10 digits") String mobile,

        @NotBlank(message = "Password is required") @Size(min = 6, message = "Password must be at least 6 characters") String password) {
}
