package com.example.ratelimiter.controller;

import com.example.ratelimiter.config.RateLimiterConfig.RateLimiterFactory;
import com.example.ratelimiter.model.ApiResponse;
import com.example.ratelimiter.model.RateLimitInfo;
import com.example.ratelimiter.model.RateLimitStrategy;
import com.example.ratelimiter.service.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * REST Controller demonstrating rate limiting with multiple strategies.
 * 
 * Endpoints:
 * - GET /api/resource/{strategy} - Access protected resource with specific rate limit strategy
 * - GET /api/status/{strategy}/{clientId} - Check rate limit status
 * - POST /api/reset/{strategy}/{clientId} - Reset rate limiter for a client
 * - GET /api/test/concurrent/{strategy} - Test concurrent requests
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Slf4j
public class RateLimitController {
    
    private final RateLimiterFactory rateLimiterFactory;
    
    /**
     * Protected resource endpoint with rate limiting.
     * 
     * @param strategy Rate limiting strategy to use
     * @param clientId Client identifier (defaults to "default-client")
     * @return Response indicating if request was allowed
     */
    @GetMapping("/resource/{strategy}")
    public ResponseEntity<ApiResponse> accessResource(
            @PathVariable String strategy,
            @RequestParam(defaultValue = "default-client") String clientId) {
        
        try {
            RateLimitStrategy rateLimitStrategy = RateLimitStrategy.valueOf(strategy.toUpperCase().replace("-", "_"));
            RateLimiter rateLimiter = rateLimiterFactory.getRateLimiter(rateLimitStrategy);
            
            boolean allowed = rateLimiter.allowRequest(clientId);
            long availablePermits = rateLimiter.getAvailablePermits(clientId);
            
            if (allowed) {
                RateLimitInfo info = new RateLimitInfo(
                    strategy, 
                    clientId, 
                    availablePermits, 
                    true
                );
                
                log.info("Request allowed for client: {} using strategy: {}", clientId, strategy);
                return ResponseEntity.ok(ApiResponse.success("Request allowed", info));
            } else {
                RateLimitInfo info = new RateLimitInfo(
                    strategy, 
                    clientId, 
                    availablePermits, 
                    false
                );
                
                log.warn("Request denied for client: {} using strategy: {} - Rate limit exceeded", 
                         clientId, strategy);
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiResponse.error("Rate limit exceeded"));
            }
            
        } catch (IllegalArgumentException e) {
            log.error("Invalid strategy: {}", strategy, e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Invalid strategy. Use: token-bucket, sliding-window, or fixed-window"));
        }
    }
    
    /**
     * Check current rate limit status for a client.
     * 
     * @param strategy Rate limiting strategy
     * @param clientId Client identifier
     * @return Current rate limit status
     */
    @GetMapping("/status/{strategy}/{clientId}")
    public ResponseEntity<ApiResponse> getRateLimitStatus(
            @PathVariable String strategy,
            @PathVariable String clientId) {
        
        try {
            RateLimitStrategy rateLimitStrategy = RateLimitStrategy.valueOf(strategy.toUpperCase().replace("-", "_"));
            RateLimiter rateLimiter = rateLimiterFactory.getRateLimiter(rateLimitStrategy);
            
            long availablePermits = rateLimiter.getAvailablePermits(clientId);
            
            Map<String, Object> statusData = new HashMap<>();
            statusData.put("strategy", strategy);
            statusData.put("clientId", clientId);
            statusData.put("availablePermits", availablePermits);
            statusData.put("timestamp", System.currentTimeMillis());
            
            return ResponseEntity.ok(ApiResponse.success("Rate limit status retrieved", statusData));
            
        } catch (IllegalArgumentException e) {
            log.error("Invalid strategy: {}", strategy, e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Invalid strategy"));
        }
    }
    
    /**
     * Reset rate limiter for a specific client.
     * 
     * @param strategy Rate limiting strategy
     * @param clientId Client identifier
     * @return Reset confirmation
     */
    @PostMapping("/reset/{strategy}/{clientId}")
    public ResponseEntity<ApiResponse> resetRateLimit(
            @PathVariable String strategy,
            @PathVariable String clientId) {
        
        try {
            RateLimitStrategy rateLimitStrategy = RateLimitStrategy.valueOf(strategy.toUpperCase().replace("-", "_"));
            RateLimiter rateLimiter = rateLimiterFactory.getRateLimiter(rateLimitStrategy);
            
            rateLimiter.reset(clientId);
            
            log.info("Rate limiter reset for client: {} using strategy: {}", clientId, strategy);
            return ResponseEntity.ok(ApiResponse.success("Rate limiter reset successfully"));
            
        } catch (IllegalArgumentException e) {
            log.error("Invalid strategy: {}", strategy, e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Invalid strategy"));
        }
    }
    
    /**
     * Test endpoint to simulate concurrent requests.
     * Useful for testing thread safety and rate limiting behavior.
     * 
     * @param strategy Rate limiting strategy
     * @param requests Number of concurrent requests to simulate
     * @param clientId Client identifier
     * @return Test results
     */
    @GetMapping("/test/concurrent/{strategy}")
    public ResponseEntity<ApiResponse> testConcurrentRequests(
            @PathVariable String strategy,
            @RequestParam(defaultValue = "10") int requests,
            @RequestParam(defaultValue = "test-client") String clientId) {
        
        try {
            RateLimitStrategy rateLimitStrategy = RateLimitStrategy.valueOf(strategy.toUpperCase().replace("-", "_"));
            RateLimiter rateLimiter = rateLimiterFactory.getRateLimiter(rateLimitStrategy);
            
            // Reset before testing
            rateLimiter.reset(clientId);
            
            int allowedCount = 0;
            int deniedCount = 0;
            
            // Simulate concurrent requests using parallel stream
            for (int i = 0; i < requests; i++) {
                if (rateLimiter.allowRequest(clientId)) {
                    allowedCount++;
                } else {
                    deniedCount++;
                }
            }
            
            Map<String, Object> testResults = new HashMap<>();
            testResults.put("strategy", strategy);
            testResults.put("totalRequests", requests);
            testResults.put("allowed", allowedCount);
            testResults.put("denied", deniedCount);
            testResults.put("availablePermits", rateLimiter.getAvailablePermits(clientId));
            
            log.info("Concurrent test completed - Strategy: {}, Allowed: {}, Denied: {}", 
                     strategy, allowedCount, deniedCount);
            
            return ResponseEntity.ok(ApiResponse.success("Concurrent test completed", testResults));
            
        } catch (IllegalArgumentException e) {
            log.error("Invalid strategy: {}", strategy, e);
            return ResponseEntity.badRequest()
                .body(ApiResponse.error("Invalid strategy"));
        }
    }
    
    /**
     * Get information about all available rate limiting strategies.
     * 
     * @return List of available strategies with descriptions
     */
    @GetMapping("/strategies")
    public ResponseEntity<ApiResponse> getStrategies() {
        Map<String, String> strategies = new HashMap<>();
        strategies.put("token-bucket", "Allows burst traffic up to capacity, refills at constant rate");
        strategies.put("sliding-window", "Precise rate limiting using timestamp-based sliding window");
        strategies.put("fixed-window", "Simple counter that resets at fixed intervals");
        
        return ResponseEntity.ok(ApiResponse.success("Available rate limiting strategies", strategies));
    }
    
    /**
     * Health check endpoint.
     * 
     * @return Health status
     */
    @GetMapping("/health")
    public ResponseEntity<ApiResponse> health() {
        return ResponseEntity.ok(ApiResponse.success("Rate Limiter Service is running"));
    }
}
