package com.example.ratelimiter.model;

/**
 * Enum representing different rate limiting strategies.
 * Each strategy has different characteristics and use cases.
 */
public enum RateLimitStrategy {
    /**
     * Token Bucket Algorithm
     * - Allows burst traffic up to bucket capacity
     * - Tokens refill at a constant rate
     * - Good for: APIs that can handle bursts
     */
    TOKEN_BUCKET,
    
    /**
     * Sliding Window Algorithm
     * - Uses timestamps to track requests
     * - Provides smooth rate limiting
     * - Good for: Precise rate limiting across time
     */
    SLIDING_WINDOW,
    
    /**
     * Fixed Window Algorithm
     * - Resets counter at fixed intervals
     * - Simple and memory efficient
     * - Good for: Simple rate limiting scenarios
     */
    FIXED_WINDOW
}
