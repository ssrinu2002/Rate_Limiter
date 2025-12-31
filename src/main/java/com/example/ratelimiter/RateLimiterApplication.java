package com.example.ratelimiter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main Spring Boot Application for Rate Limiter Demo
 * 
 * This application demonstrates production-ready rate limiting with multiple strategies:
 * - Token Bucket Algorithm
 * - Sliding Window Algorithm
 * - Fixed Window Algorithm
 * 
 * All implementations are thread-safe and designed for high-concurrency scenarios.
 */
@SpringBootApplication
public class RateLimiterApplication {

    public static void main(String[] args) {
        SpringApplication.run(RateLimiterApplication.class, args);
    }
}
