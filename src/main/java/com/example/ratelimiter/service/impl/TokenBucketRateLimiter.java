package com.example.ratelimiter.service.impl;

import com.example.ratelimiter.model.RateLimitStrategy;
import com.example.ratelimiter.service.RateLimiter;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe Token Bucket Rate Limiter Implementation.
 * 
 * Algorithm:
 * - Maintains a bucket of tokens for each key
 * - Tokens are added at a constant rate (refill rate)
 * - Each request consumes one token
 * - If no tokens available, request is denied
 * - Allows burst traffic up to bucket capacity
 * 
 * Thread Safety:
 * - Uses ConcurrentHashMap for storing buckets
 * - Uses AtomicLong for token counts and timestamps
 * - Lock-free token consumption using compareAndSet
 * 
 * Time Complexity: O(1) for allowRequest
 * Space Complexity: O(n) where n is number of unique keys
 */
@Slf4j
public class TokenBucketRateLimiter implements RateLimiter {
    
    private final long capacity;
    private final double refillRate; // tokens per second
    private final ConcurrentHashMap<String, TokenBucket> buckets;
    
    public TokenBucketRateLimiter(long capacity, double refillRate) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        if (refillRate <= 0) {
            throw new IllegalArgumentException("Refill rate must be positive");
        }
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.buckets = new ConcurrentHashMap<>();
    }
    
    @Override
    public boolean allowRequest(String key) {
        TokenBucket bucket = buckets.computeIfAbsent(key, k -> new TokenBucket(capacity));
        return bucket.tryConsume();
    }
    
    @Override
    public long getAvailablePermits(String key) {
        TokenBucket bucket = buckets.get(key);
        if (bucket == null) {
            return capacity;
        }
        return bucket.getAvailableTokens();
    }
    
    @Override
    public void reset(String key) {
        buckets.remove(key);
        log.debug("Reset token bucket for key: {}", key);
    }
    
    @Override
    public RateLimitStrategy getStrategy() {
        return RateLimitStrategy.TOKEN_BUCKET;
    }
    
    /**
     * Inner class representing a token bucket for a single key.
     * Thread-safe using atomic operations.
     */
    private class TokenBucket {
        private final AtomicLong tokens;
        private final AtomicLong lastRefillTimestamp;
        
        public TokenBucket(long initialTokens) {
            this.tokens = new AtomicLong(initialTokens);
            this.lastRefillTimestamp = new AtomicLong(System.nanoTime());
        }
        
        /**
         * Attempts to consume one token from the bucket.
         * Refills tokens based on elapsed time before consuming.
         * 
         * @return true if token was consumed, false if bucket is empty
         */
        public boolean tryConsume() {
            refill();
            
            long currentTokens;
            do {
                currentTokens = tokens.get();
                if (currentTokens <= 0) {
                    log.debug("Token bucket empty, request denied");
                    return false;
                }
            } while (!tokens.compareAndSet(currentTokens, currentTokens - 1));
            
            log.debug("Token consumed, remaining tokens: {}", currentTokens - 1);
            return true;
        }
        
        /**
         * Refills tokens based on elapsed time since last refill.
         * Uses atomic operations to ensure thread safety.
         */
        private void refill() {
            long now = System.nanoTime();
            long lastRefill;
            long newTokens;
            
            do {
                lastRefill = lastRefillTimestamp.get();
                long elapsedNanos = now - lastRefill;
                double elapsedSeconds = elapsedNanos / 1_000_000_000.0;
                long tokensToAdd = (long) (elapsedSeconds * refillRate);
                
                if (tokensToAdd <= 0) {
                    return; // No tokens to add yet
                }
                
                long currentTokens = tokens.get();
                newTokens = Math.min(capacity, currentTokens + tokensToAdd);
                
            } while (!lastRefillTimestamp.compareAndSet(lastRefill, now));
            
            tokens.set(newTokens);
            log.debug("Refilled tokens to: {}", newTokens);
        }
        
        public long getAvailableTokens() {
            refill();
            return tokens.get();
        }
    }
}
