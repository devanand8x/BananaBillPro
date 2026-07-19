package com.bananabill.common.service;

import com.bananabill.common.dto.CreateUserRequest;
import com.bananabill.common.dto.UserDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Admin Service Interface — Defines administrative user management operations.
 */
public interface IAdminService {

    /**
     * Get all users with pagination.
     */
    Page<UserDTO> getAllUsers(Pageable pageable);

    /**
     * Create a new user (admin action).
     */
    UserDTO createUser(CreateUserRequest request);

    /**
     * Update roles for an existing user.
     */
    UserDTO updateUserRoles(String userId, List<String> roles);

    /**
     * Delete a user by ID.
     */
    void deleteUser(String userId);
}
