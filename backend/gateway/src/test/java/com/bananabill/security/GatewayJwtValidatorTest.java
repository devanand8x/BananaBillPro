package com.bananabill.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for {@link GatewayJwtValidator}.
 *
 * Pure unit tests — no Spring context.
 * Validates that the gateway correctly accepts/rejects JWTs.
 */
class GatewayJwtValidatorTest {

    private static final String TEST_SECRET =
            "MyDevelopmentSecretKeyForJWTTokenGenerationMustBeAtLeast256BitsLong123456";

    private GatewayJwtValidator validator;
    private SecretKey testKey;

    @BeforeEach
    void setup() {
        validator = new GatewayJwtValidator(TEST_SECRET);
        testKey = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
    }

    private String buildToken(String userId, long expiryMs) {
        return Jwts.builder()
                .subject(userId)
                .claim("mobile", "9876543210")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiryMs))
                .signWith(testKey)
                .compact();
    }

    @Test
    @DisplayName("Valid token returns correct claims")
    void validateAndExtract_validToken_returnsCorrectClaims() {
        String token = buildToken("user-123", 60_000);

        Claims claims = validator.validateAndExtract(token);

        assertThat(claims.getSubject()).isEqualTo("user-123");
        assertThat(claims.get("mobile", String.class)).isEqualTo("9876543210");
    }

    @Test
    @DisplayName("Expired token throws ExpiredJwtException")
    void validateAndExtract_expiredToken_throwsException() {
        // Token expired 1 second ago
        String token = buildToken("user-456", -1000);

        assertThatThrownBy(() -> validator.validateAndExtract(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("Token signed with wrong key is rejected")
    void validateAndExtract_wrongKeySignature_throwsException() {
        // Sign with different key
        SecretKey wrongKey = Keys.hmacShaKeyFor(
                "WrongKeyWrongKeyWrongKeyWrongKeyWrongKeyWrongKeyWrongKey!!"
                        .getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .subject("user-789")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(wrongKey)
                .compact();

        assertThatThrownBy(() -> validator.validateAndExtract(token))
                .isInstanceOf(Exception.class)
                .hasMessageContaining("signature");
    }

    @Test
    @DisplayName("Malformed token is rejected")
    void validateAndExtract_malformedToken_throwsException() {
        assertThatThrownBy(() -> validator.validateAndExtract("not.a.jwt"))
                .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("extractSubjectSafe returns null (not throw) on invalid token")
    void extractSubjectSafe_invalidToken_returnsNullGracefully() {
        String subject = validator.extractSubjectSafe("garbage-token-value");

        assertThat(subject).isNull();
    }

    @Test
    @DisplayName("extractSubjectSafe returns userId on valid token")
    void extractSubjectSafe_validToken_returnsUserId() {
        String token = buildToken("user-safe-123", 60_000);

        String subject = validator.extractSubjectSafe(token);

        assertThat(subject).isEqualTo("user-safe-123");
    }
}
