package com.bananabill.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

/**
 * Rate limiting filter using Redis
 * Protects API endpoints from abuse
 */
@Component
@ConditionalOnProperty(name = "rate.limit.enabled", havingValue = "true", matchIfMissing = false)
public class RateLimitingFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(RateLimitingFilter.class);

    // Redis key prefixes — named constants prevent typo bugs
    private static final String KEY_AUTH      = "rate_limit:auth:";
    private static final String KEY_WHATSAPP  = "rate_limit:whatsapp:";
    private static final String KEY_GLOBAL    = "rate_limit:global:";

    private final RedisTemplate<String, String> redisTemplate;

    @Value("${rate.limit.global:100}")
    private int globalLimit;

    @Value("${rate.limit.auth:10}")
    private int authLimit;

    @Value("${rate.limit.whatsapp:5}")  // Configurable — not a magic number
    private int whatsappLimit;

    @Value("${rate.limit.window:60}")
    private int windowSeconds;

    /**
     * Constructor injection preferred over field injection (testability, immutability).
     * Redis bean may be absent in test profiles — handled via graceful degradation in filter.
     */
    public RateLimitingFilter(@Autowired(required = false) RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        // Skip rate limiting if Redis is not available
        if (redisTemplate == null) {
            filterChain.doFilter(request, response);
            return;
        }

        // Wrap all Redis operations in try-catch for graceful degradation.
        // If Redis is down, allow requests through rather than crashing the service.
        try {
            String clientId = getClientId(request);
            String endpoint = request.getRequestURI();
            int limit;
            String key;

            // Apply stricter limits for auth endpoints
            if (endpoint.contains("/auth/login") || endpoint.contains("/auth/register")) {
                limit = authLimit;
                key = KEY_AUTH + clientId;
            }
            // Apply strict limits for WhatsApp endpoints (prevent message spam)
            else if (endpoint.contains("/whatsapp") || endpoint.contains("/send-bill") ||
                    endpoint.contains("/send-statement") || endpoint.contains("/send-payment")) {
                limit = whatsappLimit;
                key = KEY_WHATSAPP + clientId;
            } else {
                limit = globalLimit;
                key = KEY_GLOBAL + clientId;
            }

            ValueOperations<String, String> ops = redisTemplate.opsForValue();
            String currentCount = ops.get(key);

            if (currentCount == null) {
                // First request in window
                ops.set(key, "1", Duration.ofSeconds(windowSeconds));
                filterChain.doFilter(request, response);
            } else {
                int count;
                try {
                    count = Integer.parseInt(currentCount);
                } catch (NumberFormatException e) {
                    // Invalid count, reset and allow through
                    ops.set(key, "1", Duration.ofSeconds(windowSeconds));
                    filterChain.doFilter(request, response);
                    return;
                }

                if (count >= limit) {
                    // Rate limit exceeded
                    logger.warn("Rate limit exceeded for {} on {}", clientId, endpoint);
                    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                    response.setContentType("application/json");
                    response.getWriter().write(String.format(
                            "{\"error\":\"Rate limit exceeded\",\"message\":\"Too many requests. Please try again later.\",\"retryAfter\":%d}",
                            windowSeconds));
                    return;
                }

                // Increment counter
                ops.increment(key);
                filterChain.doFilter(request, response);
            }
        } catch (Exception e) {
            // Redis is down or unreachable — log and allow the request through
            logger.warn("Rate limiting unavailable (Redis error), allowing request through: {}", e.getMessage());
            filterChain.doFilter(request, response);
        }
    }

    private String getClientId(HttpServletRequest request) {
        // X-Real-IP is set by nginx from $remote_addr — cannot be spoofed by clients.
        // Prefer it over X-Forwarded-For which can be forged by sending a custom header.
        String realIp = request.getHeader("X-Real-IP");
        if (isValidIp(realIp)) {
            return realIp.trim();
        }

        // Fallback: take the FIRST entry of X-Forwarded-For (our nginx's entry, not client's).
        // Nginx appends $remote_addr last, but $proxy_add_x_forwarded_for puts it last.
        // When exactly 1 trusted proxy (nginx) is in front, first IP is always the real client.
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            String firstIp = xForwardedFor.split(",")[0].trim();
            if (isValidIp(firstIp)) {
                return firstIp;
            }
        }

        // Direct connection fallback (local dev without nginx)
        return request.getRemoteAddr();
    }

    /** Basic IP validation — rejects obviously spoofed non-IP strings. */
    private boolean isValidIp(String ip) {
        if (ip == null || ip.isBlank()) return false;
        // Matches IPv4 and simple IPv6
        return ip.matches("^[\\d.]+$") || ip.matches("^[0-9a-fA-F:]+$");
    }
}
