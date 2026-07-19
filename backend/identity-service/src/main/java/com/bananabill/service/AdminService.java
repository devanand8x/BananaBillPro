package com.bananabill.service;

import com.bananabill.common.dto.CreateUserRequest;
import com.bananabill.common.dto.UserDTO;
import com.bananabill.common.exception.ResourceNotFoundException;
import com.bananabill.common.exception.ValidationException;
import com.bananabill.common.model.User;
import com.bananabill.common.repository.UserRepository;
import com.bananabill.common.service.IAdminService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Admin Service — Handles administrative user management operations.
 */
@Service
@RequiredArgsConstructor
public class AdminService implements IAdminService {

    private static final Logger logger = LoggerFactory.getLogger(AdminService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public Page<UserDTO> getAllUsers(Pageable pageable) {
        logger.debug("Fetching all users (Page: {}, Size: {})", pageable.getPageNumber(), pageable.getPageSize());
        return userRepository.findAll(pageable).map(this::toDto);
    }

    @Override
    public UserDTO createUser(CreateUserRequest request) {
        if (userRepository.findByMobileNumber(request.mobileNumber()).isPresent()) {
            throw new ValidationException("User with this mobile number already exists");
        }

        User newUser = new User(
                request.name(),
                request.mobileNumber(),
                passwordEncoder.encode(request.password()));
        newUser = userRepository.save(newUser);

        logger.info("Admin created new user: ****{}", maskMobile(request.mobileNumber()));

        return toDto(newUser);
    }

    @Override
    public UserDTO updateUserRoles(String userId, List<String> roles) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        user.setRoles(roles);
        user = userRepository.save(user);

        logger.info("Admin updated roles for user: ****{}", maskMobile(user.getMobileNumber()));

        return toDto(user);
    }

    @Override
    public void deleteUser(String userId) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User", "id", userId);
        }

        userRepository.deleteById(userId);
        logger.info("Admin deleted user with id: {}", userId);
    }

    // ==================== HELPER METHODS ====================

    private UserDTO toDto(User user) {
        return new UserDTO(user.getId(), user.getName(), user.getMobileNumber(), user.getRoles());
    }

    private String maskMobile(String mobile) {
        if (mobile == null || mobile.length() < 4)
            return "****";
        return mobile.substring(mobile.length() - 4);
    }
}
