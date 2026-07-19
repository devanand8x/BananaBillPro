package com.bananabill.common.dto;

/**
 * Auth Response DTO - Returns JWT token and user info after login
 */
public record AuthResponse(
        String token,
        String type,
        UserDTO user) {
    public AuthResponse(String token, UserDTO user) {
        this(token, "Bearer", user);
    }
}
