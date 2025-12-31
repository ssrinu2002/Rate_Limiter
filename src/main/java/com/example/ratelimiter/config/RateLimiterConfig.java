package com.example.ratelimiter.config;

import com.example.ratelimiter.model.RateLimitStrategy;
import com.example.ratelimiter.service.RateLimiter;
import com.example.ratelimiter.service.impl.FixedWindowRateLimiter;
import com.example.ratelimiter.service.impl.SlidingWindowRateLimiter;
import com.example.ratelimiter.service.impl.TokenBucketRateLimiter;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Configuration class for Rate Limiter beans.
 * Creates and configures all rate limiter strategies.
 */
@Configuration
@ConfigurationProperties(prefix = "rate-limiter")
@Data
public class RateLimiterConfig {
    
    private Map<String, StrategyConfig> strategies = new ConcurrentHashMap<>();
    
    @Data
    public static class StrategyConfig {
        private Long capacity;
        private Double refillRate;
        private Integer maxRequests;
        private Long windowSizeSeconds;
    }
    
    /**
     * Creates a Token Bucket rate limiter bean.
     */
    @Bean(name = "tokenBucketRateLimiter")
    public RateLimiter tokenBucketRateLimiter() {
        StrategyConfig config = strategies.get("token-bucket");
        if (config == null) {
            // Default configuration
            return new TokenBucketRateLimiter(100, 10);
        }
        return new TokenBucketRateLimiter(
            config.getCapacity() != null ? config.getCapacity() : 100,
            config.getRefillRate() != null ? config.getRefillRate() : 10.0
        );
    }
    
    /**
     * Creates a Sliding Window rate limiter bean.
     */
    @Bean(name = "slidingWindowRateLimiter")
    public RateLimiter slidingWindowRateLimiter() {
        StrategyConfig config = strategies.get("sliding-window");
        if (config == null) {
            // Default configuration
            return new SlidingWindowRateLimiter(100, 60);
        }
        return new SlidingWindowRateLimiter(
            config.getMaxRequests() != null ? config.getMaxRequests() : 100,
            config.getWindowSizeSeconds() != null ? config.getWindowSizeSeconds() : 60
        );
    }
    
    /**
     * Creates a Fixed Window rate limiter bean.
     */
    @Bean(name = "fixedWindowRateLimiter")
    public RateLimiter fixedWindowRateLimiter() {
        StrategyConfig config = strategies.get("fixed-window");
        if (config == null) {
            // Default configuration
            return new FixedWindowRateLimiter(50, 60);
        }
        return new FixedWindowRateLimiter(
            config.getMaxRequests() != null ? config.getMaxRequests() : 50,
            config.getWindowSizeSeconds() != null ? config.getWindowSizeSeconds() : 60
        );
    }
    
    /**
     * Factory for getting rate limiter by strategy.
     */
    @Bean
    public RateLimiterFactory rateLimiterFactory(
            RateLimiter tokenBucketRateLimiter,
            RateLimiter slidingWindowRateLimiter,
            RateLimiter fixedWindowRateLimiter) {
        
        Map<RateLimitStrategy, RateLimiter> limiters = new ConcurrentHashMap<>();
        limiters.put(RateLimitStrategy.TOKEN_BUCKET, tokenBucketRateLimiter);
        limiters.put(RateLimitStrategy.SLIDING_WINDOW, slidingWindowRateLimiter);
        limiters.put(RateLimitStrategy.FIXED_WINDOW, fixedWindowRateLimiter);
        
        return new RateLimiterFactory(limiters);
    }
    
    /**
     * Factory class for retrieving rate limiters by strategy.
     */
    public static class RateLimiterFactory {
        private final Map<RateLimitStrategy, RateLimiter> limiters;
        
        public RateLimiterFactory(Map<RateLimitStrategy, RateLimiter> limiters) {
            this.limiters = limiters;
        }
        
        public RateLimiter getRateLimiter(RateLimitStrategy strategy) {
            RateLimiter limiter = limiters.get(strategy);
            if (limiter == null) {
                throw new IllegalArgumentException("Unknown rate limit strategy: " + strategy);
            }
            return limiter;
        }
    }
}
