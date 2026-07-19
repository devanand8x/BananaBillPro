package com.bananabill.controller;

import com.bananabill.common.dto.response.ApiResponse;
import com.bananabill.common.exception.ValidationException;
import com.bananabill.common.service.IOtpService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * OTP Controller — Handles OTP send/verify for password reset flow.
 *
 * <p>Migrated from monolith to identity-service (auth domain ownership).</p>
 * <p>No manual try-catch — errors are handled by {@link com.bananabill.common.exception.GlobalExceptionHandler}.</p>
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class OtpController {

    private static final Logger logger = LoggerFactory.getLogger(OtpController.class);

    private final IOtpService otpService;

    /**
     * Send OTP to mobile number.
     * POST /api/auth/send-otp
     */
    @PostMapping("/send-otp")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> sendOtp(@RequestBody Map<String, String> body) throws Exception {
        String mobile = body.get("mobile");
        String action = body.getOrDefault("action", "login");

        if (mobile == null || mobile.isBlank()) {
            throw new ValidationException("mobile", "mobile is required");
        }

        boolean ok = otpService.sendOtp(mobile, action);
        if (!ok) {
            throw new RuntimeException("Failed to send OTP. Please try again.");
        }

        logger.info("OTP sent to ******{}", mobile.substring(Math.max(0, mobile.length() - 4)));
        return ResponseEntity.ok(ApiResponse.success("OTP sent successfully", Map.of("success", true)));
    }

    /**
     * Verify OTP and return token.
     * POST /api/auth/verify-otp
     */
    @PostMapping("/verify-otp")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verifyOtp(@RequestBody Map<String, String> body) {
        String mobile = body.get("mobile");
        String otp = body.get("otp");
        String action = body.getOrDefault("action", "login");

        if (mobile == null || otp == null) {
            throw new ValidationException("mobile and otp are required");
        }

        var tokenOpt = otpService.verifyOtp(mobile, otp, action);
        if (tokenOpt.isEmpty()) {
            throw new ValidationException("otp", "Invalid or expired OTP");
        }

        String token = tokenOpt.get();
        Map<String, Object> data = Map.of(
                "success", true,
                "token", token,
                "action_link", "/reset-password#access_token=" + token
        );

        return ResponseEntity.ok(ApiResponse.success("OTP verified successfully", data));
    }
}
