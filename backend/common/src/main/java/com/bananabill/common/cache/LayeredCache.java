package com.bananabill.common.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.concurrent.Callable;

/**
 * Custom Spring Cache implementation that combines a local L1 cache (Caffeine)
 * and a distributed L2 cache (Redis).
 */
public class LayeredCache implements Cache {
    private static final Logger logger = LoggerFactory.getLogger(LayeredCache.class);

    private final String name;
    private final Cache l1Cache;
    private final Cache l2Cache;
    private final RedisTemplate<String, Object> redisTemplate;
    private final String topic;

    public LayeredCache(String name, Cache l1Cache, Cache l2Cache, RedisTemplate<String, Object> redisTemplate,
            String topic) {
        this.name = name;
        this.l1Cache = l1Cache;
        this.l2Cache = l2Cache;
        this.redisTemplate = redisTemplate;
        this.topic = topic;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Object getNativeCache() {
        return this;
    }

    @Override
    public ValueWrapper get(Object key) {
        // 1. Check L1
        ValueWrapper wrapper = l1Cache.get(key);
        if (wrapper != null) {
            logger.debug("L1 cache hit for key: {}", key);
            return wrapper;
        }

        // 2. Check L2
        wrapper = l2Cache.get(key);
        if (wrapper != null) {
            logger.debug("L1 cache miss, L2 cache hit for key: {}", key);
            // Populate L1
            l1Cache.put(key, wrapper.get());
            return wrapper;
        }

        return null;
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T get(Object key, Class<T> type) {
        ValueWrapper wrapper = get(key);
        return wrapper != null ? (T) wrapper.get() : null;
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T get(Object key, Callable<T> valueLoader) {
        ValueWrapper wrapper = get(key);
        if (wrapper != null) {
            return (T) wrapper.get();
        }

        synchronized (key.toString().intern()) {
            wrapper = get(key);
            if (wrapper != null) {
                return (T) wrapper.get();
            }

            try {
                T value = valueLoader.call();
                put(key, value);
                return value;
            } catch (Exception e) {
                throw new ValueRetrievalException(key, valueLoader, e);
            }
        }
    }

    @Override
    public void put(Object key, Object value) {
        // 1. Put into L2
        l2Cache.put(key, value);

        // 2. Invalidate L1 locally
        l1Cache.evict(key);

        // 3. Publish invalidation for other nodes
        publishMessage(key);
    }

    @Override
    public void evict(Object key) {
        // 1. Evict from L2
        l2Cache.evict(key);

        // 2. Invalidate L1 locally
        l1Cache.evict(key);

        // 3. Publish invalidation for other nodes
        publishMessage(key);
    }

    @Override
    public void clear() {
        l2Cache.clear();
        l1Cache.clear();
        publishMessage("*");
    }

    /**
     * Evicts only from the local L1 cache.
     * Called when a sync message is received from another node via Redis Pub/Sub.
     */
    public void evictL1Only(Object key) {
        if ("*".equals(key)) {
            l1Cache.clear();
        } else {
            l1Cache.evict(key);
        }
    }

    private void publishMessage(Object key) {
        String message = name + ":" + key;
        redisTemplate.convertAndSend(topic, message);
    }
}
