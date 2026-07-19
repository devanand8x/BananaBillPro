package com.bananabill.common.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JWT Token Provider
 * Handles creation and validation of Access Tokens and Refresh Tokens
 * 
 * Token Strategy:
 * - Access Token: 15 minutes (short-lived, used for API calls)
 * - Refresh Token: 7 days (long-lived, used to get new access tokens)
 */
@Component
public class JwtTokenProvider {

    private static final Logger logger = LoggerFactory.getLogger(JwtTokenProvider.class);

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.access-token.expiration:900000}") // 15 minutes default
    private long accessTokenExpiration;

    @Value("${jwt.refresh-token.expiration:604800000}") // 7 days default
    private long refreshTokenExpiration;

    @jakarta.annotation.PostConstruct
    public void validateSecret() {
        if (jwtSecret == null || jwtSecret.isEmpty()) {
            String errorMsg = "CRITICAL: JWT_SECRET environment variable is not set. Set it before starting the application.";
            logger.error(errorMsg);
            throw new IllegalStateException(errorMsg);
        }

        if (jwtSecret.length() < 32) {
            String errorMsg = "CRITICAL: JWT secret must be at least 256 bits (32 characters). Current length: " + jwtSecret.length();
            logger.error(errorMsg);
            throw new IllegalStateException(errorMsg);
        }

        // Check if the secret matches the known insecure default
        if ("9a4f2c3b5d6e7f8a9b0c1d2e3f4a5b6c7d8e9f0a1b2c3d4e5f6a7b8c9d0e1f2a".equals(jwtSecret) ||
            "your-very-secure-256-bit-secret-key-change-in-production-please".equals(jwtSecret)) {
            String errorMsg = "CRITICAL: Default/insecure JWT secret detected. Please set a secure JWT_SECRET environment variable immediately.";
            logger.error(errorMsg);
            throw new IllegalStateException(errorMsg);
        }

        logger.info("✓ JWT secret validation passed");
    }

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    // ==================== ACCESS TOKEN ====================

    /**
     * Generate Access Token (short-lived)
     */
    public String generateAccessToken(String mobileNumber, String userId, List<String> roles) {
        return generateAccessToken(mobileNumber, userId, null, roles);
    }

    /**
     * Generate Access Token with user name included in claims
     */
    public String generateAccessToken(String mobileNumber, String userId, String name, List<String> roles) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + accessTokenExpiration);

        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("roles", roles);
        claims.put("type", "ACCESS");
        claims.put("jti", UUID.randomUUID().toString());
        if (name != null) {
            claims.put("name", name);
        }

        return Jwts.builder()
                .claims(claims)
                .subject(mobileNumber)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * Generate Access Token (backward compatible — no userId).
     *
     * @deprecated Use {@link #generateAccessToken(String, String, String, List)} instead.
     *             This method generates tokens without a userId claim, which breaks
     *             user-scoped data isolation. Will be removed in v2.0.0.
     */
    @Deprecated(since = "1.1.0", forRemoval = true)
    public String generateToken(String mobileNumber) {
        return generateAccessToken(mobileNumber, null, List.of("USER"));
    }

    // ==================== REFRESH TOKEN ====================

    /**
     * Generate Refresh Token (long-lived)
     */
    public String generateRefreshToken(String mobileNumber, String userId) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + refreshTokenExpiration);

        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("type", "REFRESH");
        claims.put("jti", UUID.randomUUID().toString());

        return Jwts.builder()
                .claims(claims)
                .subject(mobileNumber)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getSigningKey())
                .compact();
    }

    // ==================== TOKEN VALIDATION ====================

    /**
     * Validate any JWT token
     */
    public boolean validateToken(String token) {
        try {
            Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (MalformedJwtException ex) {
            logger.warn("Invalid JWT token");
        } catch (ExpiredJwtException ex) {
            logger.debug("Expired JWT token");
        } catch (UnsupportedJwtException ex) {
            logger.warn("Unsupported JWT token");
        } catch (IllegalArgumentException ex) {
            logger.warn("JWT claims string is empty");
        } catch (Exception ex) {
            logger.error("JWT validation error", ex);
        }
        return false;
    }

    /**
     * Check if token is expired
     */
    public boolean isTokenExpired(String token) {
        try {
            Claims claims = getClaims(token);
            return claims.getExpiration().before(new Date());
        } catch (ExpiredJwtException ex) {
            return true;
        } catch (Exception ex) {
            return true;
        }
    }

    // ==================== EXTRACT CLAIMS ====================

    /**
     * Get mobile number from token
     */
    public String getMobileNumberFromToken(String token) {
        return getClaims(token).getSubject();
    }

    /**
     * Get user ID from token
     */
    public String getUserIdFromToken(String token) {
        Claims claims = getClaims(token);
        return (String) claims.get("userId");
    }

    /**
     * Get token type (ACCESS or REFRESH)
     */
    public String getTokenType(String token) {
        Claims claims = getClaims(token);
        return (String) claims.get("type");
    }

    /**
     * Get expiration date from token
     */
    public Date getExpirationFromToken(String token) {
        return getClaims(token).getExpiration();
    }

    /**
     * Get unique JWT ID (JTI) from token
     */
    public String getJtiFromToken(String token) {
        return (String) getClaims(token).get("jti");
    }

    /**
     * Get roles from token
     */
    @SuppressWarnings("unchecked")
    public List<String> getRolesFromToken(String token) {
        Object roles = getClaims(token).get("roles");
        if (roles instanceof List) {
            return (List<String>) roles;
        }
        return List.of("USER");
    }

    /**
     * Get user name from token
     */
    public String getNameFromToken(String token) {
        return (String) getClaims(token).get("name");
    }

    /**
     * Parse claims from token
     */
    private Claims getClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    // ==================== TOKEN RESOLUTION ====================

    /**
     * Extract Bearer token from Authorization header value.
     *
     * @param bearerToken the raw "Bearer xxx" header value
     * @return the token string, or null if header is missing/malformed
     */
    public String resolveToken(String bearerToken) {
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }

    // ==================== GETTERS FOR EXPIRATION ====================

    public long getAccessTokenExpiration() {
        return accessTokenExpiration;
    }

    public long getRefreshTokenExpiration() {
        return refreshTokenExpiration;
    }
}
