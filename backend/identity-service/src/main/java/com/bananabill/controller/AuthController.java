package com.bananabill.controller;

import com.bananabill.common.dto.*;
import com.bananabill.common.dto.response.ApiResponse;
import com.bananabill.common.exception.ValidationException;
import com.bananabill.common.model.User;
import com.bananabill.common.security.JwtTokenProvider;
import com.bananabill.common.security.TokenBlacklistService;
import com.bananabill.common.service.IAuthService;
import com.bananabill.common.service.IRefreshTokenService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Authentication Controller
 * Handles registration, login, token refresh, and logout
 *
 * Token Strategy:
 * - Access Token: 15 min expiry, used for API calls
 * - Refresh Token: 7 days expiry, used to get new access tokens
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final IAuthService authService;
    private final IRefreshTokenService refreshTokenService;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenBlacklistService blacklistService;

    /**
     * Register new user
     * POST /api/auth/register
     */
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<TokenResponse>> register(@Valid @RequestBody RegisterRequest request,
            HttpServletResponse response) {
        logger.info("Registration attempt for mobile: ******{}",
                request.mobile().substring(Math.max(0, request.mobile().length() - 4)));

        TokenResponse tokenResponse = authService.register(request);
        setTokenCookies(response, tokenResponse);

        logger.info("User registered successfully");
        return ResponseEntity.ok(ApiResponse.success("Registration successful", tokenResponse));
    }

    /**
     * User login
     * POST /api/auth/login
     */
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<TokenResponse>> login(@Valid @RequestBody LoginRequest request,
            HttpServletResponse response) {
        logger.info("Login attempt for mobile: ******{}",
                request.mobile().substring(Math.max(0, request.mobile().length() - 4)));

        TokenResponse tokenResponse = authService.login(request);
        setTokenCookies(response, tokenResponse);

        logger.info("User logged in successfully");
        return ResponseEntity.ok(ApiResponse.success("Login successful", tokenResponse));
    }

    /**
     * Refresh access token using refresh token
     * POST /api/auth/refresh
     */
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<Void>> refreshToken(
            @CookieValue(name = "refreshToken", required = false) String refreshToken,
            HttpServletResponse response) {

        if (refreshToken == null) {
            throw new ValidationException("Refresh token is missing");
        }

        logger.debug("Token refresh attempt");
        Map<String, String> tokens = refreshTokenService.refreshTokens(refreshToken);

        setTokenCookies(response, tokens.get("accessToken"), tokens.get("refreshToken"));

        return ResponseEntity.ok(ApiResponse.success("Token refreshed"));
    }

    /**
     * Logout - revoke current refresh token
     * POST /api/auth/logout
     */
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @CookieValue(name = "accessToken", required = false) String accessToken,
            @CookieValue(name = "refreshToken", required = false) String refreshToken,
            HttpServletResponse response) {

        if (accessToken != null) {
            String jti = jwtTokenProvider.getJtiFromToken(accessToken);
            long expiryMillis = jwtTokenProvider.getExpirationFromToken(accessToken).getTime()
                    - System.currentTimeMillis();
            if (expiryMillis > 0) {
                blacklistService.blacklistToken(jti, expiryMillis);
            }
        }

        if (refreshToken != null) {
            authService.logout(refreshToken);
        }

        clearTokenCookies(response);
        logger.info("User logged out and tokens invalidated");
        return ResponseEntity.ok(ApiResponse.success("Logged out successfully"));
    }

    /**
     * Logout from all devices - revoke all refresh tokens
     * POST /api/auth/logout-all
     */
    @PostMapping("/logout-all")
    public ResponseEntity<ApiResponse<Void>> logoutAll() {
        User user = (User) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();

        authService.logoutAll(user.getId());

        logger.info("User logged out from all devices");
        return ResponseEntity.ok(ApiResponse.success("Logged out from all devices"));
    }

    /**
     * Get current authenticated user
     * GET /api/auth/me
     */
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserDTO>> getCurrentUser() {
        User user = (User) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();

        UserDTO userDTO = new UserDTO(
                user.getId(),
                user.getName(),
                user.getMobileNumber(),
                user.getRoles());

        return ResponseEntity.ok(ApiResponse.success(userDTO));
    }

    /**
     * Get active session count
     * GET /api/auth/sessions
     */
    @GetMapping("/sessions")
    public ResponseEntity<ApiResponse<Map<String, Long>>> getActiveSessions() {
        User user = (User) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();

        long count = refreshTokenService.getActiveSessionCount(user.getId());

        return ResponseEntity.ok(ApiResponse.success(Map.of("activeSessions", count)));
    }

    /**
     * Update password (after OTP verification).
     *
     * <p>Note: This endpoint uses a token from the OTP flow (not the session cookie),
     * so Spring Security context is not populated. We extract the mobile number
     * directly from the token.</p>
     *
     * POST /api/auth/update-password
     */
    @PostMapping("/update-password")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> updatePassword(
            @RequestHeader(value = "Authorization") String authorization,
            @Valid @RequestBody UpdatePasswordRequest request) {

        String token = jwtTokenProvider.resolveToken(authorization);
        if (token == null || !jwtTokenProvider.validateToken(token)) {
            throw new ValidationException("Invalid or expired token");
        }

        var passwordResult = com.bananabill.common.security.PasswordValidator.validate(request.password());
        if (!passwordResult.isValid()) {
            throw new ValidationException("password", passwordResult.error());
        }

        String mobile = jwtTokenProvider.getMobileNumberFromToken(token);
        authService.updatePasswordByMobile(mobile, request.password());

        logger.info("Password updated for user: ******{}", mobile.substring(Math.max(0, mobile.length() - 4)));
        return ResponseEntity.ok(ApiResponse.success("Password updated successfully", Map.of("success", true)));
    }

    // ========== HELPER METHODS ==========

    /**
     * Whether to set the Secure flag on cookies.
     * Must be true in production (HTTPS). Set to false only for local HTTP dev.
     */
    @org.springframework.beans.factory.annotation.Value("${security.cookie.secure:true}")
    private boolean secureCookies;

    private void setTokenCookies(HttpServletResponse response, TokenResponse tokenResponse) {
        setTokenCookies(response, tokenResponse.accessToken(), tokenResponse.refreshToken());
    }

    private void setTokenCookies(HttpServletResponse response, String accessToken, String refreshToken) {
        // accessToken: broad path (used by API calls)
        addCookie(response, "accessToken",  accessToken,  (int) jwtTokenProvider.getAccessTokenExpiration()  / 1000, "/");
        // refreshToken: scoped to /auth/refresh only — limits its exposure to only the refresh endpoint
        addCookie(response, "refreshToken", refreshToken, (int) jwtTokenProvider.getRefreshTokenExpiration() / 1000, "/auth/refresh");
    }

    /**
     * Write a secure cookie to the response.
     *
     * <p>Flags set:
     * <ul>
     *   <li>{@code HttpOnly}  — not accessible via JavaScript (XSS protection)</li>
     *   <li>{@code Secure}    — only sent over HTTPS (configurable via {@code security.cookie.secure})</li>
     *   <li>{@code SameSite=Strict} — not sent on cross-site requests (CSRF protection)</li>
     * </ul>
     */
    private void addCookie(HttpServletResponse response, String name, String value, int maxAge, String path) {
        String secureFlag = secureCookies ? "; Secure" : "";
        String cookieHeader = String.format(
                "%s=%s; Max-Age=%d; Path=%s; HttpOnly; SameSite=Strict%s",
                name, value == null ? "" : value, maxAge, path, secureFlag);
        response.addHeader("Set-Cookie", cookieHeader);
    }

    private void clearTokenCookies(HttpServletResponse response) {
        addCookie(response, "accessToken",  "", 0, "/");
        addCookie(response, "refreshToken", "", 0, "/auth/refresh");
    }
}
