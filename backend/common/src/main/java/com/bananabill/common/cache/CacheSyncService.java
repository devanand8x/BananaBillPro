package com.bananabill.common.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Service;

/**
 * Service to handle L2-to-L1 cache eviction synchronization.
 * Listens for messages on Redis and evicts local L1 entries.
 */
@Service
@ConditionalOnProperty(name = "spring.cache.type", havingValue = "redis")
public class CacheSyncService implements MessageListener {
    private static final Logger logger = LoggerFactory.getLogger(CacheSyncService.class);

    private final com.bananabill.common.cache.LayeredCacheManager cacheManager;

    public CacheSyncService(com.bananabill.common.cache.LayeredCacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String body = new String(message.getBody());
        logger.debug("Received cache sync message: {}", body);

        try {
            // Message format: "cacheName:key" or "cacheName:*"
            String[] parts = body.split(":", 2);
            if (parts.length < 2)
                return;

            String cacheName = parts[0].replace("\"", ""); // Handle potential JSON quotes
            String key = parts[1].replace("\"", "");

            com.bananabill.common.cache.LayeredCache cache = cacheManager.getLayeredCache(cacheName);
            if (cache != null) {
                cache.evictL1Only(key);
            }
        } catch (Exception e) {
            logger.error("Error processing cache sync message: {}", body, e);
        }
    }
}
