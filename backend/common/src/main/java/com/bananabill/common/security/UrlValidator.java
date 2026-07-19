package com.bananabill.common.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.net.URI;
import java.util.Set;


public class UrlValidator {

    private static final Logger log = LoggerFactory.getLogger(UrlValidator.class);
    private static final Set<String> ALLOWED_DOMAINS = Set.of("res.cloudinary.com", "localhost");

    public static String validateImageUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank())
            return null;
        if (imageUrl.startsWith("data:"))
            return imageUrl;
        try {
            URI uri = URI.create(imageUrl);
            String host = uri.getHost();
            if (host != null && ALLOWED_DOMAINS.contains(host)) {
                return imageUrl;
            }
            log.error("Untrusted image domain: {}", host);
            throw new SecurityException("Untrusted image domain: " + host);
        } catch (Exception e) {
            log.error("Invalid image URL: {}", imageUrl);
            throw new SecurityException("Invalid image URL");
        }
    }
}
