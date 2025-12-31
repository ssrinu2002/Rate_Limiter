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
 * Comprehensive tests for SlidingWindowRateLimiter.
 * Tests both correctness and thread safety.
 */
@DisplayName("Sliding Window Rate Limiter Tests")
class SlidingWindowRateLimiterTest {
    
    private SlidingWindowRateLimiter rateLimiter;
    
    @BeforeEach
    void setUp() {
        // Create rate limiter with max=10 requests, window=2 seconds
        rateLimiter = new SlidingWindowRateLimiter(10, 2);
    }
    
    @Test
    @DisplayName("Should allow requests up to max limit")
    void testAllowRequestsUpToLimit() {
        String key = "test-client";
        
        // Should allow 10 requests
        for (int i = 0; i < 10; i++) {
            assertTrue(rateLimiter.allowRequest(key), 
                "Request " + (i + 1) + " should be allowed");
        }
        
        // 11th request should be denied
        assertFalse(rateLimiter.allowRequest(key), 
            "Request beyond limit should be denied");
    }
    
    @Test
    @DisplayName("Should allow requests after window expires")
    void testWindowExpiration() throws InterruptedException {
        String key = "test-client";
        
        // Consume all requests
        for (int i = 0; i < 10; i++) {
            rateLimiter.allowRequest(key);
        }
        
        // Wait for window to expire (2.5 seconds)
        Thread.sleep(2500);
        
        // Should allow new requests after window expires
        assertTrue(rateLimiter.allowRequest(key), 
            "Request should be allowed after window expires");
    }
    
    @Test
    @DisplayName("Should track available permits correctly")
    void testAvailablePermits() {
        String key = "test-client";
        
        assertEquals(10, rateLimiter.getAvailablePermits(key), 
            "Initial permits should equal max requests");
        
        rateLimiter.allowRequest(key);
        assertEquals(9, rateLimiter.getAvailablePermits(key), 
            "Permits should decrease after request");
    }
    
    @Test
    @DisplayName("Should reset rate limiter")
    void testReset() {
        String key = "test-client";
        
        // Consume some requests
        for (int i = 0; i < 5; i++) {
            rateLimiter.allowRequest(key);
        }
        
        rateLimiter.reset(key);
        
        // After reset, should have full capacity
        assertEquals(10, rateLimiter.getAvailablePermits(key), 
            "Permits should be reset to max");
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
        
        // Should allow max 10 requests
        assertEquals(10, allowedRequests.get(), 
            "Should allow exactly max requests");
        assertEquals(90, deniedRequests.get(), 
            "Remaining requests should be denied");
    }
    
    @Test
    @DisplayName("Should isolate different keys")
    void testKeyIsolation() {
        String key1 = "client-1";
        String key2 = "client-2";
        
        // Exhaust requests for key1
        for (int i = 0; i < 10; i++) {
            rateLimiter.allowRequest(key1);
        }
        
        // key2 should still have full capacity
        assertTrue(rateLimiter.allowRequest(key2), 
            "Different keys should be isolated");
    }
    
    @Test
    @DisplayName("Should return correct strategy")
    void testGetStrategy() {
        assertEquals(RateLimitStrategy.SLIDING_WINDOW, rateLimiter.getStrategy(),
            "Strategy should be SLIDING_WINDOW");
    }
    
    @Test
    @DisplayName("Should throw exception for invalid parameters")
    void testInvalidParameters() {
        assertThrows(IllegalArgumentException.class, 
            () -> new SlidingWindowRateLimiter(0, 5),
            "Should throw exception for zero max requests");
        
        assertThrows(IllegalArgumentException.class, 
            () -> new SlidingWindowRateLimiter(10, 0),
            "Should throw exception for zero window size");
        
        assertThrows(IllegalArgumentException.class, 
            () -> new SlidingWindowRateLimiter(-1, 5),
            "Should throw exception for negative max requests");
    }
    
    @Test
    @DisplayName("Should handle gradual window sliding")
    void testGradualWindowSliding() throws InterruptedException {
        String key = "sliding-client";
        
        // Make 5 requests
        for (int i = 0; i < 5; i++) {
            rateLimiter.allowRequest(key);
        }
        
        // Wait 1 second (half the window)
        Thread.sleep(1000);
        
        // Make 5 more requests (total 10, should be at limit)
        for (int i = 0; i < 5; i++) {
            rateLimiter.allowRequest(key);
        }
        
        // This should be denied
        assertFalse(rateLimiter.allowRequest(key), 
            "Request should be denied at limit");
        
        // Wait another 1.5 seconds (first 5 requests should expire)
        Thread.sleep(1500);
        
        // Should allow new requests as first batch expired
        assertTrue(rateLimiter.allowRequest(key), 
            "Request should be allowed after partial window expiry");
    }
}
