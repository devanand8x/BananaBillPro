package com.bananabill.common.dto;

import com.bananabill.common.security.Sanitized;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for admin user creation.
 *
 * <p>
 * Replaces the raw {@code Map<String, String>} that was previously
 * used in {@code AdminController.createUser()}. Uses Bean Validation
 * (JSR-380) for field-level validation.
 * </p>
 *
 * @param name         the user's full name
 * @param mobileNumber Indian mobile number (10 digits, starts with 6-9)
 * @param password     password (minimum 8 characters)
 */
public record CreateUserRequest(
                @NotBlank(message = "Name is required") @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters") @Sanitized(message = "User name contains invalid characters") String name,

                @NotBlank(message = "Mobile number is required") @Pattern(regexp = "^[6-9]\\d{9}$", message = "Invalid mobile number format") String mobileNumber,

                @NotBlank(message = "Password is required") @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters") String password) {
}
