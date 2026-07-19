package com.bananabill.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Gateway Fallback Controller.
 * 
 * Called by the CircuitBreaker filter when a downstream service is:
 * - Down (connection refused)
 * - Too slow (response timeout)
 * - Circuit is OPEN (too many recent failures)
 *
 * Returns a clean, structured JSON error instead of raw 502/504.
 */
@RestController
@RequestMapping("/fallback")
public class GatewayFallbackController {

    private static final Logger logger = LoggerFactory.getLogger(GatewayFallbackController.class);

    @GetMapping("/{service}")
    public Mono<Map<String, Object>> serviceFallback(
            @PathVariable String service,
            @RequestHeader(value = "X-CB-State", required = false) String cbState) {
        
        logger.warn("⚡ Circuit breaker fallback triggered for service: {} (state: {})", service, cbState);
        return Mono.just(buildFallbackResponse(service));
    }

    @PostMapping("/{service}")
    public Mono<Map<String, Object>> serviceFallbackPost(
            @PathVariable String service) {
        
        logger.warn("⚡ Circuit breaker fallback triggered for service: {} (POST)", service);
        return Mono.just(buildFallbackResponse(service));
    }

    @PutMapping("/{service}")
    public Mono<Map<String, Object>> serviceFallbackPut(
            @PathVariable String service) {
        
        logger.warn("⚡ Circuit breaker fallback triggered for service: {} (PUT)", service);
        return Mono.just(buildFallbackResponse(service));
    }

    @DeleteMapping("/{service}")
    public Mono<Map<String, Object>> serviceFallbackDelete(
            @PathVariable String service) {
        
        logger.warn("⚡ Circuit breaker fallback triggered for service: {} (DELETE)", service);
        return Mono.just(buildFallbackResponse(service));
    }

    private Map<String, Object> buildFallbackResponse(String service) {
        String friendlyName = switch (service) {
            case "billing" -> "Billing Service";
            case "identity" -> "Identity/Auth Service";
            case "farmer" -> "Farmer Service";
            case "analytics" -> "Analytics/Reports Service";
            default -> service + " Service";
        };

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", false);
        response.put("status", HttpStatus.SERVICE_UNAVAILABLE.value());
        response.put("error", "Service Temporarily Unavailable");
        response.put("message", friendlyName + " is temporarily unavailable. Please try again in a few seconds.");
        response.put("service", service);
        response.put("timestamp", Instant.now().toString());
        response.put("retryable", true);
        return response;
    }
}
