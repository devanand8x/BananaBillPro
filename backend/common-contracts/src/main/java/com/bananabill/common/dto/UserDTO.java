package com.bananabill.common.dto;

import java.util.List;

/**
 * User DTO - Safe user data exposed to frontend (no password!)
 */
public record UserDTO(
        String id,
        String name,
        String mobileNumber,
        List<String> roles) {
}
