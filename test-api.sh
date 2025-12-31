#!/bin/bash

# Rate Limiter Test Scripts

echo -e "\n\033[1;36m=== Testing Token Bucket Strategy ===\033[0m"

echo -e "\n\033[1;33m1. Making 10 successful requests...\033[0m"
for i in {1..10}; do
    curl -s "http://localhost:8080/api/resource/token-bucket?clientId=test-user" | jq -r '"Request \('"$i"') - Success: \(.success), Available: \(.data.availablePermits)"'
done

echo -e "\n\033[1;33m2. Making request that should be rate limited...\033[0m"
response=$(curl -s -w "%{http_code}" "http://localhost:8080/api/resource/token-bucket?clientId=test-user")
if [[ $response == *"429"* ]]; then
    echo -e "\033[1;32mRequest denied - Rate limit exceeded (expected)\033[0m"
else
    echo -e "\033[1;31mRequest allowed (unexpected)\033[0m"
fi

echo -e "\n\033[1;33m3. Checking status...\033[0m"
curl -s "http://localhost:8080/api/status/token-bucket/test-user" | jq -r '"Available permits: \(.data.availablePermits)"'

echo -e "\n\033[1;33m4. Resetting rate limiter...\033[0m"
curl -s -X POST "http://localhost:8080/api/reset/token-bucket/test-user" | jq -r '"Reset successful: \(.success)"'

# Test Sliding Window Strategy
echo -e "\n\n\033[1;36m=== Testing Sliding Window Strategy ===\033[0m"

echo -e "\n\033[1;33m1. Testing concurrent requests...\033[0m"
curl -s "http://localhost:8080/api/test/concurrent/sliding-window?requests=20&clientId=concurrent-user" | jq '.data'

# Test Fixed Window Strategy
echo -e "\n\n\033[1;36m=== Testing Fixed Window Strategy ===\033[0m"

echo -e "\n\033[1;33m1. Making requests up to limit...\033[0m"
for i in {1..5}; do
    curl -s "http://localhost:8080/api/resource/fixed-window?clientId=fixed-user" | jq -r '"Request \('"$i"') - Success: \(.success)"'
done

# Get all strategies
echo -e "\n\n\033[1;36m=== Available Strategies ===\033[0m"
curl -s "http://localhost:8080/api/strategies" | jq '.data'

echo -e "\n\n\033[1;36m=== All Tests Completed ===\033[0m"
