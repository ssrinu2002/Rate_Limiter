package com.example.ratelimiter.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response object containing rate limiter statistics.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RateLimitInfo {
    private String strategy;
    private String clientId;
    private long availablePermits;
    private boolean allowed;
    private long timestamp;
    
    public RateLimitInfo(String strategy, String clientId, long availablePermits, boolean allowed) {
        this.strategy = strategy;
        this.clientId = clientId;
        this.availablePermits = availablePermits;
        this.allowed = allowed;
        this.timestamp = System.currentTimeMillis();
    }
}
