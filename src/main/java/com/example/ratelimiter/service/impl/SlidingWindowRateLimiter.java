package com.example.ratelimiter.service.impl;

import com.example.ratelimiter.model.RateLimitStrategy;
import com.example.ratelimiter.service.RateLimiter;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe Sliding Window Rate Limiter Implementation.
 * 
 * Algorithm:
 * - Maintains a queue of timestamps for each request
 * - Removes timestamps older than the window size
 * - Counts requests within the sliding window
 * - Provides smooth rate limiting across time
 * 
 * Thread Safety:
 * - Uses ConcurrentHashMap for storing windows
 * - Uses ConcurrentLinkedQueue for timestamp storage
 * - Synchronized cleanup of old timestamps
 * 
 * Time Complexity: O(n) for allowRequest where n is requests in window
 * Space Complexity: O(m*n) where m is keys, n is max requests
 */
@Slf4j
public class SlidingWindowRateLimiter implements RateLimiter {
    
    private final int maxRequests;
    private final long windowSizeMillis;
    private final ConcurrentHashMap<String, SlidingWindow> windows;
    
    public SlidingWindowRateLimiter(int maxRequests, long windowSizeSeconds) {
        if (maxRequests <= 0) {
            throw new IllegalArgumentException("Max requests must be positive");
        }
        if (windowSizeSeconds <= 0) {
            throw new IllegalArgumentException("Window size must be positive");
        }
        this.maxRequests = maxRequests;
        this.windowSizeMillis = windowSizeSeconds * 1000;
        this.windows = new ConcurrentHashMap<>();
    }
    
    @Override
    public boolean allowRequest(String key) {
        SlidingWindow window = windows.computeIfAbsent(key, k -> new SlidingWindow());
        return window.allowRequest();
    }
    
    @Override
    public long getAvailablePermits(String key) {
        SlidingWindow window = windows.get(key);
        if (window == null) {
            return maxRequests;
        }
        return Math.max(0, maxRequests - window.getCurrentCount());
    }
    
    @Override
    public void reset(String key) {
        windows.remove(key);
        log.debug("Reset sliding window for key: {}", key);
    }
    
    @Override
    public RateLimitStrategy getStrategy() {
        return RateLimitStrategy.SLIDING_WINDOW;
    }
    
    /**
     * Inner class representing a sliding window for a single key.
     * Thread-safe using ConcurrentLinkedQueue and synchronized cleanup.
     */
    private class SlidingWindow {
        private final ConcurrentLinkedQueue<Long> timestamps;
        private final AtomicInteger approximateSize;
        
        public SlidingWindow() {
            this.timestamps = new ConcurrentLinkedQueue<>();
            this.approximateSize = new AtomicInteger(0);
        }
        
        /**
         * Checks if request is allowed and records it if so.
         * Removes expired timestamps before checking.
         * 
         * @return true if request is allowed, false otherwise
         */
        public boolean allowRequest() {
            long now = System.currentTimeMillis();
            removeExpiredTimestamps(now);
            
            // Synchronized block to ensure atomic check-and-add
            synchronized (this) {
                removeExpiredTimestamps(now); // Double-check after acquiring lock
                
                if (timestamps.size() < maxRequests) {
                    timestamps.offer(now);
                    approximateSize.incrementAndGet();
                    log.debug("Request allowed, current count: {}/{}", timestamps.size(), maxRequests);
                    return true;
                }
            }
            
            log.debug("Request denied, limit exceeded: {}/{}", timestamps.size(), maxRequests);
            return false;
        }
        
        /**
         * Removes timestamps that are outside the sliding window.
         * 
         * @param now Current timestamp in milliseconds
         */
        private void removeExpiredTimestamps(long now) {
            long threshold = now - windowSizeMillis;
            
            // Remove expired timestamps from the head of the queue
            while (true) {
                Long timestamp = timestamps.peek();
                if (timestamp == null || timestamp >= threshold) {
                    break;
                }
                if (timestamps.poll() != null) {
                    approximateSize.decrementAndGet();
                }
            }
        }
        
        /**
         * Gets the current count of requests in the window.
         * Note: This is an approximate count for performance.
         * 
         * @return Approximate number of requests in the current window
         */
        public int getCurrentCount() {
            removeExpiredTimestamps(System.currentTimeMillis());
            return timestamps.size();
        }
    }
}
