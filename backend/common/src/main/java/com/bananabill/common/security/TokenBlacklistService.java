package com.bananabill.common.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.TimeUnit;

/**
 * Token Blacklist Service
 * Handles invalidation of JWT tokens (logout) using Redis.
 * Gracefully degrades when Redis is unavailable (dev mode).
 */
@Service
public class TokenBlacklistService {

    private static final Logger logger = LoggerFactory.getLogger(TokenBlacklistService.class);

    private final RedisTemplate<String, Object> redisTemplate;
    private static final String BLACKLIST_PREFIX = "bananabill:blacklist:";

    public TokenBlacklistService(@Autowired(required = false) RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
        if (redisTemplate == null) {
            logger.warn("⚠️  Redis unavailable — token blacklisting disabled (tokens cannot be revoked until Redis is configured)");
        }
    }

    /**
     * Add a token JTI to the blacklist with an expiry
     */
    public void blacklistToken(String jti, long expirationMillis) {
        if (jti == null || redisTemplate == null)
            return;

        try {
            String key = BLACKLIST_PREFIX + jti;
            redisTemplate.opsForValue().set(key, "revoked", expirationMillis, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            logger.warn("Redis unavailable - cannot blacklist token: {}", e.getMessage());
        }
    }

    /**
     * Check if a token JTI is blacklisted
     */
    public boolean isBlacklisted(String jti) {
        if (jti == null || redisTemplate == null)
            return false;

        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_PREFIX + jti));
        } catch (Exception e) {
            logger.warn("Redis unavailable - cannot check token blacklist: {}", e.getMessage());
            return false;
        }
    }
}

