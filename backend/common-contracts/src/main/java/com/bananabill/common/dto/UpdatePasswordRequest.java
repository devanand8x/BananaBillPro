package com.bananabill.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for password update operations.
 *
 * <p>
 * Replaces the raw {@code Map<String, String>} that was previously
 * used in {@code AuthController.updatePassword()}.
 * </p>
 *
 * @param password the new password (minimum 8 characters)
 */
public record UpdatePasswordRequest(
        @NotBlank(message = "Password is required") @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters") String password) {
}
