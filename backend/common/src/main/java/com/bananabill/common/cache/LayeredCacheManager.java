package com.bananabill.common.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spring CacheManager that creates and manages LayeredCache instances.
 */
public class LayeredCacheManager implements CacheManager {

    private final CacheManager l1Manager;
    private final CacheManager l2Manager;
    private final RedisTemplate<String, Object> redisTemplate;
    private final String topic;
    private final Map<String, LayeredCache> layeredCaches = new ConcurrentHashMap<>();

    public LayeredCacheManager(CacheManager l1Manager, CacheManager l2Manager,
            RedisTemplate<String, Object> redisTemplate, String topic) {
        this.l1Manager = l1Manager;
        this.l2Manager = l2Manager;
        this.redisTemplate = redisTemplate;
        this.topic = topic;
    }

    @Override
    public Cache getCache(String name) {
        return layeredCaches.computeIfAbsent(name, n -> {
            Cache l1 = l1Manager.getCache(n);
            Cache l2 = l2Manager.getCache(n);
            return new LayeredCache(n, l1, l2, redisTemplate, topic);
        });
    }

    @Override
    public Collection<String> getCacheNames() {
        return Collections.unmodifiableSet(layeredCaches.keySet());
    }

    /**
     * Specialized method for the sync service to access the LayeredCache
     * specifically.
     */
    public LayeredCache getLayeredCache(String name) {
        Cache cache = getCache(name);
        if (cache instanceof LayeredCache) {
            return (LayeredCache) cache;
        }
        return null;
    }
}
