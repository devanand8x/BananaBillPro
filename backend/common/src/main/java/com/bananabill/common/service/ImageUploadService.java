package com.bananabill.common.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Image Upload Service - Uploads base64 images to Cloudinary for public URLs
 * Required for Twilio WhatsApp which needs HTTPS URLs for media
 */
@Service
public class ImageUploadService implements IImageUploadService {

    private static final Logger logger = LoggerFactory.getLogger(ImageUploadService.class);

    @Value("${cloudinary.cloud.name:}")
    private String cloudName;

    @Value("${cloudinary.upload.preset:}")
    private String uploadPreset;

    /**
     * RestTemplate with explicit timeouts.
     * - connectTimeout: 5s  — fail fast if Cloudinary is unreachable
     * - readTimeout:    10s — image uploads can be slow (large base64)
     * No timeout = billing thread blocks indefinitely on a hung upload.
     */
    private final RestTemplate restTemplate;

    public ImageUploadService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);   // 5s connect timeout
        factory.setReadTimeout(10_000);     // 10s read timeout
        this.restTemplate = new RestTemplate(factory);
    }

    @jakarta.annotation.PostConstruct
    public void init() {
        if (cloudName != null && !cloudName.isBlank() && uploadPreset != null && !uploadPreset.isBlank()) {
            logger.info("Cloudinary configured: cloud={}, preset={}", cloudName, uploadPreset);
        } else {
            logger.warn("Cloudinary NOT configured - WhatsApp images will be text-only");
        }
    }

    /**
     * Upload base64 image to Cloudinary and return public URL.
     * Uses unsigned upload with upload preset.
     * Retries up to 3 times on transient failures (network, 5xx).
     * Does NOT retry on 4xx (bad config, auth error).
     *
     * @param base64Image Base64 encoded image (with or without data URI prefix)
     * @return Public HTTPS URL of uploaded image, or null on failure
     */
    public String uploadBase64Image(String base64Image) {
        logger.info("=== uploadBase64Image called, image size: {} chars ===",
                base64Image != null ? base64Image.length() : 0);

        if (cloudName == null || cloudName.isBlank() || uploadPreset == null || uploadPreset.isBlank()) {
            logger.warn("Cloudinary not configured - cannot upload image");
            return null;
        }

        logger.info("Cloudinary config OK, uploading to cloud: {}, preset: {}", cloudName, uploadPreset);

        try {
            String uploadUrl = "https://api.cloudinary.com/v1_1/" + cloudName + "/image/upload";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            String imageData = base64Image.startsWith("data:") ? base64Image
                    : "data:image/png;base64," + base64Image;

            java.util.Map<String, String> body = new java.util.HashMap<>();
            body.put("file", imageData);
            body.put("upload_preset", uploadPreset);
            body.put("public_id", "bill_" + System.currentTimeMillis());

            HttpEntity<java.util.Map<String, String>> request = new HttpEntity<>(body, headers);

            // Upload with retry (max 3 attempts, exponential backoff: 500ms, 1000ms)
            ResponseEntity<Map> response = null;
            Exception lastException = null;
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    @SuppressWarnings("rawtypes")
                    ResponseEntity<Map> resp = restTemplate.postForEntity(uploadUrl, request, Map.class);
                    response = resp;
                    break; // success — exit retry loop
                } catch (org.springframework.web.client.HttpClientErrorException e) {
                    // 4xx — bad config/auth, don't retry
                    logger.error("Cloudinary client error (attempt {}): {} - {}",
                            attempt, e.getStatusCode(), e.getResponseBodyAsString());
                    return null;
                } catch (Exception e) {
                    lastException = e;
                    logger.warn("Cloudinary upload attempt {}/3 failed: {}", attempt, e.getMessage());
                    if (attempt < 3) {
                        try {
                            Thread.sleep(500L * attempt); // 500ms, 1000ms
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    }
                }
            }

            if (response == null) {
                logger.error("Cloudinary upload failed after 3 attempts: {}",
                        lastException != null ? lastException.getMessage() : "unknown");
                return null;
            }

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                String secureUrl = (String) response.getBody().get("secure_url");
                if (secureUrl != null) {
                    logger.info("Image uploaded to Cloudinary successfully: {}", secureUrl);
                    return secureUrl;
                }
            }

            logger.error("Failed to upload image to Cloudinary: {}", response.getBody());
            return null;

        } catch (org.springframework.web.client.HttpServerErrorException e) {
            logger.error("Cloudinary server error: {} - Response: {}", e.getStatusCode(), e.getResponseBodyAsString());
            return null;
        } catch (Exception e) {
            logger.error("Error uploading image to Cloudinary: {} - Type: {}", e.getMessage(), e.getClass().getName());
            return null;
        }
    }

    /**
     * Check if Cloudinary is configured
     */
    public boolean isConfigured() {
        return cloudName != null && !cloudName.isBlank()
                && uploadPreset != null && !uploadPreset.isBlank();
    }
}
