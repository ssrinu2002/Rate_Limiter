# Rate Limiter with Multiple Strategies

A production-ready Spring Boot application implementing rate limiting with multiple strategies using Java 17. This project demonstrates thread-safe, concurrent rate limiting algorithms designed for high-performance scenarios.

## 🚀 Features

### Rate Limiting Strategies

1. **Token Bucket Algorithm**
   - Allows burst traffic up to bucket capacity
   - Tokens refill at a constant rate
   - Best for: APIs that can handle traffic bursts
   - Thread-safe using AtomicLong and ConcurrentHashMap

2. **Sliding Window Algorithm**
   - Uses timestamps to track individual requests
   - Provides smooth, precise rate limiting
   - Best for: Strict rate limiting requirements
   - Thread-safe using ConcurrentLinkedQueue and synchronized blocks

3. **Fixed Window Algorithm**
   - Resets counter at fixed time intervals
   - Simple and memory-efficient
   - Best for: Simple rate limiting scenarios
   - Thread-safe using AtomicInteger and AtomicLong

## 🏗️ Architecture

### Thread Safety Design

- **Lock-free operations**: Uses atomic operations (compareAndSet) where possible
- **Concurrent data structures**: ConcurrentHashMap, ConcurrentLinkedQueue, AtomicLong, AtomicInteger
- **Fine-grained locking**: Synchronized blocks only where necessary
- **Isolation**: Each client key has independent rate limiting state

### Project Structure

```
src/
├── main/
│   ├── java/com/example/ratelimiter/
│   │   ├── RateLimiterApplication.java
│   │   ├── config/
│   │   │   └── RateLimiterConfig.java
│   │   ├── controller/
│   │   │   └── RateLimitController.java
│   │   ├── model/
│   │   │   ├── ApiResponse.java
│   │   │   ├── RateLimitInfo.java
│   │   │   └── RateLimitStrategy.java
│   │   └── service/
│   │       ├── RateLimiter.java
│   │       └── impl/
│   │           ├── TokenBucketRateLimiter.java
│   │           ├── SlidingWindowRateLimiter.java
│   │           └── FixedWindowRateLimiter.java
│   └── resources/
│       └── application.yml
└── test/
    └── java/com/example/ratelimiter/service/impl/
        ├── TokenBucketRateLimiterTest.java
        ├── SlidingWindowRateLimiterTest.java
        └── FixedWindowRateLimiterTest.java
```

## 🔧 Configuration

Edit `src/main/resources/application.yml` to configure rate limiting strategies:

```yaml
rate-limiter:
  strategies:
    token-bucket:
      capacity: 100           # Maximum tokens in bucket
      refill-rate: 10        # Tokens added per second
    sliding-window:
      max-requests: 100      # Maximum requests in window
      window-size-seconds: 60
    fixed-window:
      max-requests: 50       # Maximum requests per window
      window-size-seconds: 60
```

## 🚀 Getting Started

### Prerequisites

- Java 17 or higher
- Maven 3.6+

### Build and Run

```bash
# Build the project
mvn clean install

# Run the application
mvn spring-boot:run

# Run tests
mvn test
```

The application will start on `http://localhost:8080`

## 📡 API Endpoints

### 1. Access Protected Resource

Test rate limiting with different strategies:

```bash
# Token Bucket Strategy
curl "http://localhost:8080/api/resource/token-bucket?clientId=user1"

# Sliding Window Strategy
curl "http://localhost:8080/api/resource/sliding-window?clientId=user1"

# Fixed Window Strategy
curl "http://localhost:8080/api/resource/fixed-window?clientId=user1"
```

**Response (Success):**
```json
{
  "success": true,
  "message": "Request allowed",
  "data": {
    "strategy": "token-bucket",
    "clientId": "user1",
    "availablePermits": 99,
    "allowed": true,
    "timestamp": 1735567890123
  },
  "timestamp": 1735567890123
}
```

**Response (Rate Limited):**
```json
{
  "success": false,
  "message": "Rate limit exceeded",
  "timestamp": 1735567890123
}
```

### 2. Check Rate Limit Status

```bash
curl "http://localhost:8080/api/status/token-bucket/user1"
```

### 3. Reset Rate Limiter

```bash
curl -X POST "http://localhost:8080/api/reset/token-bucket/user1"
```

### 4. Test Concurrent Requests

```bash
curl "http://localhost:8080/api/test/concurrent/token-bucket?requests=50&clientId=test-user"
```

### 5. Get Available Strategies

```bash
curl "http://localhost:8080/api/strategies"
```

### 6. Health Check

```bash
curl "http://localhost:8080/api/health"
```

## 🧪 Testing

The project includes comprehensive tests for all rate limiting strategies:

- **Correctness tests**: Verify rate limiting logic
- **Thread-safety tests**: Concurrent request handling
- **Edge case tests**: Window expiration, race conditions
- **Isolation tests**: Key independence

Run tests with:
```bash
mvn test
```

## 📊 Performance Characteristics

| Strategy | Time Complexity | Space Complexity | Allows Bursts | Precision |
|----------|----------------|------------------|---------------|-----------|
| Token Bucket | O(1) | O(n) | ✅ Yes | Medium |
| Sliding Window | O(m) | O(n×m) | ❌ No | High |
| Fixed Window | O(1) | O(n) | ⚠️ At boundaries | Low |

*where n = number of unique keys, m = requests per window*

## 🔐 Thread Safety Guarantees

### Token Bucket
- Uses `AtomicLong` for token count and last refill timestamp
- Lock-free token consumption using `compareAndSet`
- Thread-safe refill calculation

### Sliding Window
- Uses `ConcurrentLinkedQueue` for timestamp storage
- Synchronized block for atomic check-and-add operations
- Thread-safe cleanup of expired timestamps

### Fixed Window
- Uses `AtomicInteger` for request counter
- Uses `AtomicLong` for window start time
- Lock-free window reset using `compareAndSet`

## 🎯 Use Cases

### Token Bucket
- API rate limiting with burst support
- Payment processing systems
- Download/upload bandwidth control

### Sliding Window
- Strict SLA enforcement
- Premium API tiers
- Precise billing-based rate limiting

### Fixed Window
- Simple API quotas
- Resource protection
- Log aggregation systems

## 🛠️ Extending the Application

### Adding a New Strategy

1. Implement the `RateLimiter` interface:
```java
public class MyRateLimiter implements RateLimiter {
    @Override
    public boolean allowRequest(String key) {
        // Your implementation
    }
    // ... other methods
}
```

2. Add configuration in `RateLimiterConfig.java`
3. Register in `RateLimiterFactory`
4. Add enum value to `RateLimitStrategy`

## 📝 Best Practices

1. **Choose the right strategy**:
   - Token Bucket: For APIs with bursty traffic
   - Sliding Window: For strict rate limiting
   - Fixed Window: For simple quotas

2. **Key selection**: Use appropriate client identifiers
   - API keys for external APIs
   - User IDs for user-based limiting
   - IP addresses for public endpoints

3. **Configuration**: Set limits based on:
   - Server capacity
   - Business requirements
   - SLA agreements

4. **Monitoring**: Use Spring Boot Actuator endpoints to monitor rate limiter performance

## 🐛 Known Limitations

### Fixed Window
- Can allow 2× max_requests at window boundaries
- Example: 50 requests at 11:59:59, 50 at 12:00:01 = 100 in 2 seconds

### Sliding Window
- Higher memory usage for high request rates
- O(n) time complexity for cleanup operations

## 📄 License

This project is created for educational purposes.

## 👥 Contributing

This is a demonstration project. Feel free to fork and modify for your needs.

## 📞 Support

For issues and questions, please create an issue in the repository.

---

**Built with ❤️ using Spring Boot and Java 17**
