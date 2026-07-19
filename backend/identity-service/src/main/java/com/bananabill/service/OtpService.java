package com.bananabill.service;

import com.bananabill.common.model.Otp;
import com.bananabill.common.repository.OtpRepository;
import com.bananabill.common.security.JwtTokenProvider;
import com.bananabill.common.service.IOtpService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * OTP Service — Handles OTP generation, delivery (Fast2SMS), and verification.
 *
 * <p>Migrated from monolith to identity-service (auth domain ownership).
 * OTP is hashed with BCrypt before storage (security best practice).
 * In dev mode (no SMS key), OTP is logged to console.</p>
 */
@Service
public class OtpService implements IOtpService {

    private static final Logger logger = LoggerFactory.getLogger(OtpService.class);

    private static final int OTP_LENGTH = 6;
    private static final int OTP_EXPIRY_SECONDS = 5 * 60; // 5 minutes
    private static final int HTTP_TIMEOUT_SECONDS = 5;

    private final OtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final String fast2SmsApiKey;

    public OtpService(
            OtpRepository otpRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            @Value("${fast2sms.api.key:}") String fast2SmsApiKey) {
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.fast2SmsApiKey = fast2SmsApiKey;
    }

    @Override
    public boolean sendOtp(String mobile, String action) throws Exception {
        // Generate 6-digit OTP
        String otp = String.valueOf((int) (100000 + Math.random() * 900000));

        // Store hashed OTP with 5 minute expiry
        Otp entry = new Otp(mobile, passwordEncoder.encode(otp),
                Instant.now().plusSeconds(OTP_EXPIRY_SECONDS), action);
        otpRepository.save(entry);

        // If Fast2SMS API key configured, send via Fast2SMS
        if (fast2SmsApiKey != null && !fast2SmsApiKey.isBlank()) {
            return sendViaSms(mobile, otp);
        }

        // Dev mode: log OTP (masked mobile)
        String maskedMobile = "******" + mobile.substring(Math.max(0, mobile.length() - 4));
        logger.info("DEV MODE — OTP for {}: {}", maskedMobile, otp);
        return true;
    }

    @Override
    public Optional<String> verifyOtp(String mobile, String otpProvided, String action) {
        Optional<Otp> found = otpRepository.findFirstByMobileNumberAndActionOrderByExpiryDesc(mobile, action);
        if (found.isEmpty())
            return Optional.empty();

        Otp entry = found.get();
        if (entry.isUsed() || entry.getExpiry().isBefore(Instant.now())) {
            return Optional.empty();
        }

        if (!passwordEncoder.matches(otpProvided, entry.getOtpHash())) {
            return Optional.empty();
        }

        // Mark used
        entry.setUsed(true);
        otpRepository.save(entry);

        // Generate JWT token for frontend
        String token = jwtTokenProvider.generateToken(mobile);
        return Optional.of(token);
    }

    /**
     * Send OTP via Fast2SMS API.
     */
    private boolean sendViaSms(String mobile, String otp) {
        String message = String.format("Your Banana Bill OTP is %s. Valid for 5 minutes.", otp);

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(HTTP_TIMEOUT_SECONDS))
                .build();
        String body = String.format(
                "{\"route\":\"q\",\"message\":\"%s\",\"language\":\"english\",\"flash\":0,\"numbers\":\"%s\"}",
                message.replace("\"", "\\\""), mobile);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://www.fast2sms.com/dev/bulkV2"))
                .timeout(Duration.ofSeconds(HTTP_TIMEOUT_SECONDS))
                .header("authorization", fast2SmsApiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() >= 200 && response.statusCode() < 300;
        } catch (Exception e) {
            logger.error("Failed to send OTP via Fast2SMS: {}", e.getMessage());
            return false;
        }
    }
}
