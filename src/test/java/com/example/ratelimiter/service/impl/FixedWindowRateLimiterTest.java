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
 * Comprehensive tests for FixedWindowRateLimiter.
 * Tests both correctness and thread safety.
 */
@DisplayName("Fixed Window Rate Limiter Tests")
class FixedWindowRateLimiterTest {
    
    private FixedWindowRateLimiter rateLimiter;
    
    @BeforeEach
    void setUp() {
        // Create rate limiter with max=10 requests, window=2 seconds
        rateLimiter = new FixedWindowRateLimiter(10, 2);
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
    @DisplayName("Should reset counter after window expires")
    void testWindowReset() throws InterruptedException {
        String key = "test-client";
        
        // Consume all requests
        for (int i = 0; i < 10; i++) {
            rateLimiter.allowRequest(key);
        }
        
        assertFalse(rateLimiter.allowRequest(key), 
            "Request should be denied at limit");
        
        // Wait for window to expire (2.5 seconds)
        Thread.sleep(2500);
        
        // Should allow new requests after window resets
        assertTrue(rateLimiter.allowRequest(key), 
            "Request should be allowed after window reset");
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
        assertEquals(RateLimitStrategy.FIXED_WINDOW, rateLimiter.getStrategy(),
            "Strategy should be FIXED_WINDOW");
    }
    
    @Test
    @DisplayName("Should throw exception for invalid parameters")
    void testInvalidParameters() {
        assertThrows(IllegalArgumentException.class, 
            () -> new FixedWindowRateLimiter(0, 5),
            "Should throw exception for zero max requests");
        
        assertThrows(IllegalArgumentException.class, 
            () -> new FixedWindowRateLimiter(10, 0),
            "Should throw exception for zero window size");
        
        assertThrows(IllegalArgumentException.class, 
            () -> new FixedWindowRateLimiter(-1, 5),
            "Should throw exception for negative max requests");
    }
    
    @Test
    @DisplayName("Should handle race condition during window reset")
    void testWindowResetRaceCondition() throws InterruptedException {
        String key = "race-client";
        
        // Consume all requests
        for (int i = 0; i < 10; i++) {
            rateLimiter.allowRequest(key);
        }
        
        // Wait for window to almost expire
        Thread.sleep(2000);
        
        // Create threads that will try to request at the same time window resets
        int threadCount = 50;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger allowedRequests = new AtomicInteger(0);
        
        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    if (rateLimiter.allowRequest(key)) {
                        allowedRequests.incrementAndGet();
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        
        latch.await(5, TimeUnit.SECONDS);
        executor.shutdown();
        
        // Should allow max 10 requests even with race condition
        assertTrue(allowedRequests.get() <= 10, 
            "Should not exceed max requests during window reset race condition");
    }
}
