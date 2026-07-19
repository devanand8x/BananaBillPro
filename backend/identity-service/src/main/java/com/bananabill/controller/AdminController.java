package com.bananabill.controller;

import com.bananabill.common.model.User;

import com.bananabill.common.dto.CreateUserRequest;
import com.bananabill.common.dto.UserDTO;
import com.bananabill.common.dto.response.ApiResponse;
import com.bananabill.common.service.IAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Admin Controller — Handles administrative user management endpoints.
 *
 * <p>
 * All endpoints require ADMIN role. Delegates business logic to
 * {@link IAdminService} (no direct repository access).
 * </p>
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private static final Logger logger = LoggerFactory.getLogger(AdminController.class);
    private final IAdminService adminService;

    /**
     * Get all users.
     * GET /api/admin/users
     *
     * @return list of user DTOs
     */
    @GetMapping("/users")
    public ResponseEntity<ApiResponse<Page<UserDTO>>> getAllUsers(Pageable pageable) {
        logger.debug("Admin fetching all users (Page: {}, Size: {})", pageable.getPageNumber(), pageable.getPageSize());
        Page<UserDTO> users = adminService.getAllUsers(pageable);
        return ResponseEntity.ok(ApiResponse.success(users));
    }

    /**
     * Create a new user (admin action).
     * POST /api/admin/users
     *
     * @param request validated user creation request
     * @return the created user DTO
     */
    @PostMapping("/users")
    public ResponseEntity<ApiResponse<UserDTO>> createUser(
            @Valid @RequestBody CreateUserRequest request) {
        logger.info("Admin creating new user");
        UserDTO user = adminService.createUser(request);
        return ResponseEntity.ok(ApiResponse.success("User created successfully", user));
    }

    /**
     * Update roles for an existing user.
     * PUT /api/admin/users/{id}/roles
     *
     * @param id    the user ID
     * @param roles the new list of roles
     * @return the updated user DTO
     */
    @PutMapping("/users/{id}/roles")
    public ResponseEntity<ApiResponse<UserDTO>> updateUserRoles(
            @PathVariable String id,
            @RequestBody List<String> roles) {
        logger.info("Admin updating roles for user: {}", id);
        UserDTO user = adminService.updateUserRoles(id, roles);
        return ResponseEntity.ok(ApiResponse.success("Roles updated successfully", user));
    }

    /**
     * Delete a user by ID.
     * DELETE /api/admin/users/{id}
     *
     * @param id the user ID
     * @return success response
     */
    @DeleteMapping("/users/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable String id) {
        logger.info("Admin deleting user: {}", id);
        adminService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.success("User deleted successfully"));
    }
}
