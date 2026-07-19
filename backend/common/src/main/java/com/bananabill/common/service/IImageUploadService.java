package com.bananabill.common.service;

/**
 * Image Upload Service Interface — Defines the contract for image hosting.
 *
 * <p>Uploads base64-encoded images to a CDN (Cloudinary) and returns
 * public HTTPS URLs suitable for Twilio WhatsApp media messages.</p>
 *
 * @see ImageUploadService
 */
public interface IImageUploadService {

    /**
     * Upload a base64-encoded image and return its public URL.
     *
     * @param base64Image base64 image data (with or without data URI prefix)
     * @return the public HTTPS URL, or {@code null} if upload failed
     */
    String uploadBase64Image(String base64Image);

    /**
     * Check whether the image hosting provider is configured.
     *
     * @return {@code true} if Cloudinary credentials are present
     */
    boolean isConfigured();
}
