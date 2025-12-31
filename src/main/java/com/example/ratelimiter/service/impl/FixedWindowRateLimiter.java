package com.example.ratelimiter.service.impl;

import com.example.ratelimiter.model.RateLimitStrategy;
import com.example.ratelimiter.service.RateLimiter;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe Fixed Window Rate Limiter Implementation.
 * 
 * Algorithm:
 * - Divides time into fixed windows
 * - Counts requests in the current window
 * - Resets counter when window expires
 * - Simple and memory efficient
 * 
 * Thread Safety:
 * - Uses ConcurrentHashMap for storing windows
 * - Uses AtomicInteger for request counters
 * - Uses AtomicLong for window start timestamps
 * - Lock-free operations using compareAndSet
 * 
 * Trade-off:
 * - Can allow 2x max_requests at window boundaries
 * - Example: 50 requests at 11:59:59, 50 at 12:00:01 = 100 in 2 seconds
 * 
 * Time Complexity: O(1) for allowRequest
 * Space Complexity: O(n) where n is number of unique keys
 */
@Slf4j
public class FixedWindowRateLimiter implements RateLimiter {
    
    private final int maxRequests;
    private final long windowSizeMillis;
    private final ConcurrentHashMap<String, FixedWindow> windows;
    
    public FixedWindowRateLimiter(int maxRequests, long windowSizeSeconds) {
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
        FixedWindow window = windows.computeIfAbsent(key, k -> new FixedWindow());
        return window.allowRequest();
    }
    
    @Override
    public long getAvailablePermits(String key) {
        FixedWindow window = windows.get(key);
        if (window == null) {
            return maxRequests;
        }
        return Math.max(0, maxRequests - window.getCurrentCount());
    }
    
    @Override
    public void reset(String key) {
        windows.remove(key);
        log.debug("Reset fixed window for key: {}", key);
    }
    
    @Override
    public RateLimitStrategy getStrategy() {
        return RateLimitStrategy.FIXED_WINDOW;
    }
    
    /**
     * Inner class representing a fixed window for a single key.
     * Thread-safe using atomic operations.
     */
    private class FixedWindow {
        private final AtomicLong windowStartTime;
        private final AtomicInteger requestCount;
        
        public FixedWindow() {
            this.windowStartTime = new AtomicLong(System.currentTimeMillis());
            this.requestCount = new AtomicInteger(0);
        }
        
        /**
         * Checks if request is allowed and increments counter if so.
         * Resets window if expired.
         * 
         * @return true if request is allowed, false otherwise
         */
        public boolean allowRequest() {
            long now = System.currentTimeMillis();
            long windowStart = windowStartTime.get();
            
            // Check if current window has expired
            if (now - windowStart >= windowSizeMillis) {
                // Try to reset window - only one thread will succeed
                if (windowStartTime.compareAndSet(windowStart, now)) {
                    requestCount.set(0);
                    log.debug("Window reset at timestamp: {}", now);
                }
            }
            
            // Increment and check counter
            int currentCount = requestCount.incrementAndGet();
            
            if (currentCount <= maxRequests) {
                log.debug("Request allowed, current count: {}/{}", currentCount, maxRequests);
                return true;
            } else {
                // Decrement back since we exceeded limit
                requestCount.decrementAndGet();
                log.debug("Request denied, limit exceeded: {}/{}", currentCount - 1, maxRequests);
                return false;
            }
        }
        
        /**
         * Gets the current request count in the window.
         * Resets if window has expired.
         * 
         * @return Current number of requests in the window
         */
        public int getCurrentCount() {
            long now = System.currentTimeMillis();
            long windowStart = windowStartTime.get();
            
            // Check if window expired
            if (now - windowStart >= windowSizeMillis) {
                return 0;
            }
            
            return requestCount.get();
        }
    }
}
