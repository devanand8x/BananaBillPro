package com.bananabill.service;

import com.bananabill.common.dto.LoginRequest;
import com.bananabill.common.dto.RegisterRequest;
import com.bananabill.common.dto.TokenResponse;
import com.bananabill.common.dto.UserDTO;
import com.bananabill.common.exception.ValidationException;
import com.bananabill.common.model.Profile;
import com.bananabill.common.model.RefreshToken;
import com.bananabill.common.model.User;
import com.bananabill.common.repository.ProfileRepository;
import com.bananabill.common.repository.UserRepository;
import com.bananabill.common.security.JwtTokenProvider;
import com.bananabill.common.service.IAuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Authentication Service
 * Handles user registration, login, and token management
 */
@Service
public class AuthService implements IAuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final RefreshTokenService refreshTokenService;

    public AuthService(
            UserRepository userRepository,
            ProfileRepository profileRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider,
            RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.refreshTokenService = refreshTokenService;
    }

    /**
     * Register new user
     */
    public TokenResponse register(RegisterRequest request) {
        validateMobileNumber(request.mobile());
        validatePassword(request.password());
        validateName(request.name());

        if (userRepository.existsByMobileNumber(request.mobile())) {
            logger.warn("Registration attempt with existing mobile: {}", maskMobile(request.mobile()));
            throw new ValidationException("This mobile number is already registered");
        }

        User user = new User(
                request.name().trim(),
                request.mobile(),
                passwordEncoder.encode(request.password()));
        user = userRepository.save(user);

        Profile profile = new Profile();
        profile.setUserId(user.getId());
        profile.setName(request.name().trim());
        profile.setMobileNumber(request.mobile());
        profileRepository.save(profile);

        logger.info("New user registered: {}", maskMobile(request.mobile()));

        return generateTokenResponse(user);
    }

    /**
     * User login
     */
    public TokenResponse login(LoginRequest request) {
        validateMobileNumber(request.mobile());

        User user = userRepository.findByMobileNumber(request.mobile())
                .orElseThrow(() -> {
                    logger.warn("Login failed - user not found: {}", maskMobile(request.mobile()));
                    return new ValidationException("Invalid credentials");
                });

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            logger.warn("Login failed - wrong password: {}", maskMobile(request.mobile()));
            throw new ValidationException("Invalid credentials");
        }

        logger.info("User logged in: {}", maskMobile(request.mobile()));

        return generateTokenResponse(user);
    }

    /**
     * Get user by mobile
     */
    public UserDTO getUserByMobile(String mobile) {
        User user = userRepository.findByMobileNumber(mobile)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return new UserDTO(user.getId(), user.getName(),
                user.getMobileNumber(), user.getRoles());
    }

    /**
     * Update password
     */
    public void updatePasswordByMobile(String mobile, String newPassword) {
        validatePassword(newPassword);

        User user = userRepository.findByMobileNumber(mobile)
                .orElseThrow(() -> new RuntimeException("User not found"));

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        refreshTokenService.revokeAllUserTokens(user.getId());

        logger.info("Password updated for user: {}", maskMobile(mobile));
    }

    /**
     * Logout - revoke specific refresh token.
     */
    public void logout(String refreshToken) {
        refreshTokenService.revokeToken(refreshToken);
    }

    /**
     * Logout from all devices by revoking all refresh tokens for the user.
     */
    public void logoutAll(String userId) {
        refreshTokenService.revokeAllUserTokens(userId);
    }

    // ========== HELPER METHODS ==========

    private TokenResponse generateTokenResponse(User user) {
        String accessToken = tokenProvider.generateAccessToken(
                user.getMobileNumber(), user.getId(), user.getName(), user.getRoles());

        RefreshToken refreshToken = refreshTokenService.createRefreshToken(
                user.getId(), user.getMobileNumber());

        UserDTO userDTO = new UserDTO(
                user.getId(),
                user.getName(),
                user.getMobileNumber(),
                user.getRoles());

        long expiresIn = tokenProvider.getAccessTokenExpiration() / 1000;

        return new TokenResponse(accessToken, refreshToken.getToken(), expiresIn, userDTO);
    }

    private void validateMobileNumber(String mobile) {
        if (mobile == null || mobile.isEmpty()) {
            throw new ValidationException("Mobile number is required");
        }
        if (!com.bananabill.common.security.MobileValidator.isValid(mobile)) {
            throw new ValidationException(
                    "Invalid mobile number. Use 10-digit Indian mobile number starting with 6, 7, 8, or 9");
        }
    }

    private void validatePassword(String password) {
        var result = com.bananabill.common.security.PasswordValidator.validate(password);
        if (!result.isValid()) {
            throw new ValidationException(result.error());
        }
    }

    private void validateName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new ValidationException("Name is required");
        }
        if (name.trim().length() < 2) {
            throw new ValidationException("Name must be at least 2 characters");
        }
        if (name.length() > 100) {
            throw new ValidationException("Name is too long");
        }
    }

    private String maskMobile(String mobile) {
        return com.bananabill.common.security.MobileValidator.mask(mobile);
    }
}
