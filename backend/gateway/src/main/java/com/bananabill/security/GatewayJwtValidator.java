package com.bananabill.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Gateway-specific JWT validator for reactive (WebFlux) context.
 *
 * Why a separate class from common JwtTokenProvider:
 * - common uses servlet-based Spring Security (non-reactive)
 * - Gateway uses WebFlux (reactive) — can't share the servlet filter
 * - Extracting validation logic here prevents it from being inlined
 *   in GatewaySecurityConfig, making it testable and maintainable.
 *
 * JWT algorithm: HMAC-SHA256 (HS256) — symmetric key shared across services.
 */
@Component
public class GatewayJwtValidator {

    private static final Logger logger = LoggerFactory.getLogger(GatewayJwtValidator.class);

    private final SecretKey secretKey;

    public GatewayJwtValidator(@Value("${jwt.secret}") String jwtSecret) {
        this.secretKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Validates the token and returns parsed claims.
     *
     * @param token the raw JWT string
     * @return parsed {@link Claims} if valid
     * @throws ExpiredJwtException   if the token has expired
     * @throws MalformedJwtException if the token is malformed
     * @throws SignatureException    if the signature doesn't match
     */
    public Claims validateAndExtract(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Returns the userId (subject) from a valid token, or null on any error.
     * Convenience method for logging — does not throw.
     */
    public String extractSubjectSafe(String token) {
        try {
            return validateAndExtract(token).getSubject();
        } catch (Exception e) {
            logger.debug("Could not extract subject from token: {}", e.getMessage());
            return null;
        }
    }
}
