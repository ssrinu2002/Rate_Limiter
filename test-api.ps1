# Rate Limiter Test Scripts

# Test Token Bucket Strategy
Write-Host "`n=== Testing Token Bucket Strategy ===" -ForegroundColor Cyan

Write-Host "`n1. Making 10 successful requests..." -ForegroundColor Yellow
for ($i = 1; $i -le 10; $i++) {
    $response = Invoke-RestMethod -Uri "http://localhost:8080/api/resource/token-bucket?clientId=test-user" -Method Get
    Write-Host "Request $i - Success: $($response.success), Available: $($response.data.availablePermits)" -ForegroundColor Green
}

Write-Host "`n2. Making request that should be rate limited..." -ForegroundColor Yellow
try {
    $response = Invoke-RestMethod -Uri "http://localhost:8080/api/resource/token-bucket?clientId=test-user" -Method Get
    Write-Host "Request allowed (unexpected)" -ForegroundColor Red
} catch {
    Write-Host "Request denied - Rate limit exceeded (expected)" -ForegroundColor Green
}

Write-Host "`n3. Checking status..." -ForegroundColor Yellow
$status = Invoke-RestMethod -Uri "http://localhost:8080/api/status/token-bucket/test-user" -Method Get
Write-Host "Available permits: $($status.data.availablePermits)" -ForegroundColor Green

Write-Host "`n4. Resetting rate limiter..." -ForegroundColor Yellow
$reset = Invoke-RestMethod -Uri "http://localhost:8080/api/reset/token-bucket/test-user" -Method Post
Write-Host "Reset successful: $($reset.success)" -ForegroundColor Green

# Test Sliding Window Strategy
Write-Host "`n`n=== Testing Sliding Window Strategy ===" -ForegroundColor Cyan

Write-Host "`n1. Testing concurrent requests..." -ForegroundColor Yellow
$concurrent = Invoke-RestMethod -Uri "http://localhost:8080/api/test/concurrent/sliding-window?requests=20&clientId=concurrent-user" -Method Get
Write-Host "Total Requests: $($concurrent.data.totalRequests)" -ForegroundColor Green
Write-Host "Allowed: $($concurrent.data.allowed)" -ForegroundColor Green
Write-Host "Denied: $($concurrent.data.denied)" -ForegroundColor Green

# Test Fixed Window Strategy
Write-Host "`n`n=== Testing Fixed Window Strategy ===" -ForegroundColor Cyan

Write-Host "`n1. Making requests up to limit..." -ForegroundColor Yellow
for ($i = 1; $i -le 5; $i++) {
    $response = Invoke-RestMethod -Uri "http://localhost:8080/api/resource/fixed-window?clientId=fixed-user" -Method Get
    Write-Host "Request $i - Success: $($response.success)" -ForegroundColor Green
}

# Get all strategies
Write-Host "`n`n=== Available Strategies ===" -ForegroundColor Cyan
$strategies = Invoke-RestMethod -Uri "http://localhost:8080/api/strategies" -Method Get
Write-Host ($strategies.data | ConvertTo-Json) -ForegroundColor Green

Write-Host "`n`n=== All Tests Completed ===" -ForegroundColor Cyan
