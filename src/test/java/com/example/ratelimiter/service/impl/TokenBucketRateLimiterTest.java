package com.example.ratelimiter.service.impl;

import com.example.ratelimiter.model.RateLimitStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive tests for TokenBucketRateLimiter.
 * Tests both correctness and thread safety.
 */
@DisplayName("Token Bucket Rate Limiter Tests")
class TokenBucketRateLimiterTest {
    
    private TokenBucketRateLimiter rateLimiter;
    
    @BeforeEach
    void setUp() {
        // Create rate limiter with capacity=10, refill=5 tokens/sec
        rateLimiter = new TokenBucketRateLimiter(10, 5);
    }
    
    @Test
    @DisplayName("Should allow requests up to capacity")
    void testAllowRequestsUpToCapacity() {
        String key = "test-client";
        
        // Should allow 10 requests (capacity)
        for (int i = 0; i < 10; i++) {
            assertTrue(rateLimiter.allowRequest(key), 
                "Request " + (i + 1) + " should be allowed");
        }
        
        // 11th request should be denied
        assertFalse(rateLimiter.allowRequest(key), 
            "Request beyond capacity should be denied");
    }
    
    @Test
    @DisplayName("Should refill tokens over time")
    void testTokenRefill() throws InterruptedException {
        String key = "test-client";
        
        // Consume all tokens
        for (int i = 0; i < 10; i++) {
            rateLimiter.allowRequest(key);
        }
        
        // Wait for refill (2 seconds = 10 tokens at 5 tokens/sec)
        Thread.sleep(2000);
        
        // Should allow more requests after refill
        assertTrue(rateLimiter.allowRequest(key), 
            "Request should be allowed after refill");
    }
    
    @Test
    @DisplayName("Should track available permits correctly")
    void testAvailablePermits() {
        String key = "test-client";
        
        assertEquals(10, rateLimiter.getAvailablePermits(key), 
            "Initial permits should equal capacity");
        
        rateLimiter.allowRequest(key);
        assertEquals(9, rateLimiter.getAvailablePermits(key), 
            "Permits should decrease after request");
    }
    
    @Test
    @DisplayName("Should reset rate limiter")
    void testReset() {
        String key = "test-client";
        
        // Consume some tokens
        for (int i = 0; i < 5; i++) {
            rateLimiter.allowRequest(key);
        }
        
        rateLimiter.reset(key);
        
        // After reset, should have full capacity
        assertEquals(10, rateLimiter.getAvailablePermits(key), 
            "Permits should be reset to capacity");
    }
    
    @Test
    @DisplayName("Should handle concurrent requests safely")
    void testConcurrentRequests() throws InterruptedException {
        String key = "concurrent-client";
        int threadCount = 20;
        int requestsPerThread = 5;
        
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger allowedRequests = new AtomicInteger(0);
        AtomicInteger deniedRequests = new AtomicInteger(0);
        
        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    for (int j = 0; j < requestsPerThread; j++) {
                        if (rateLimiter.allowRequest(key)) {
                            allowedRequests.incrementAndGet();
                        } else {
                            deniedRequests.incrementAndGet();
                        }
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        
        latch.await(5, TimeUnit.SECONDS);
        executor.shutdown();
        
        // Total requests = 20 * 5 = 100
        // Should allow max 10 (capacity)
        assertEquals(10, allowedRequests.get(), 
            "Should allow exactly capacity requests");
        assertEquals(90, deniedRequests.get(), 
            "Remaining requests should be denied");
    }
    
    @Test
    @DisplayName("Should isolate different keys")
    void testKeyIsolation() {
        String key1 = "client-1";
        String key2 = "client-2";
        
        // Exhaust tokens for key1
        for (int i = 0; i < 10; i++) {
            rateLimiter.allowRequest(key1);
        }
        
        // key2 should still have full capacity
        assertTrue(rateLimiter.allowRequest(key2), 
            "Different keys should be isolated");
        assertEquals(10, rateLimiter.getAvailablePermits(key1) + 10, 
            "Key1 should have no permits");
    }
    
    @Test
    @DisplayName("Should return correct strategy")
    void testGetStrategy() {
        assertEquals(RateLimitStrategy.TOKEN_BUCKET, rateLimiter.getStrategy(),
            "Strategy should be TOKEN_BUCKET");
    }
    
    @Test
    @DisplayName("Should throw exception for invalid parameters")
    void testInvalidParameters() {
        assertThrows(IllegalArgumentException.class, 
            () -> new TokenBucketRateLimiter(0, 5),
            "Should throw exception for zero capacity");
        
        assertThrows(IllegalArgumentException.class, 
            () -> new TokenBucketRateLimiter(10, 0),
            "Should throw exception for zero refill rate");
        
        assertThrows(IllegalArgumentException.class, 
            () -> new TokenBucketRateLimiter(-1, 5),
            "Should throw exception for negative capacity");
    }
}
