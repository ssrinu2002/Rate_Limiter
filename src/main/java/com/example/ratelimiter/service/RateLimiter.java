package com.example.ratelimiter.service;

/**
 * Interface for rate limiter implementations.
 * All implementations must be thread-safe and production-ready.
 */
public interface RateLimiter {
    
    /**
     * Attempts to acquire permission to proceed with an operation.
     * This method is thread-safe and non-blocking.
     * 
     * @param key Unique identifier for the client/resource being rate limited
     * @return true if request is allowed, false if rate limit exceeded
     */
    boolean allowRequest(String key);
    
    /**
     * Gets the current number of available permits/tokens for a given key.
     * Useful for monitoring and diagnostics.
     * 
     * @param key Unique identifier for the client/resource
     * @return Number of available permits, or -1 if not applicable
     */
    long getAvailablePermits(String key);
    
    /**
     * Resets the rate limiter state for a specific key.
     * Useful for testing or manual intervention.
     * 
     * @param key Unique identifier for the client/resource
     */
    void reset(String key);
    
    /**
     * Gets the strategy type of this rate limiter.
     * 
     * @return The rate limiting strategy
     */
    com.example.ratelimiter.model.RateLimitStrategy getStrategy();
}
