#!/usr/bin/env pwsh
<#
.SYNOPSIS
    Test toàn bộ luồng từ Frontend đến Backend

.DESCRIPTION
    Script này test:
    1. Gateway có chạy không
    2. Services có chạy không  
    3. Login có hoạt động không
    4. API có trả về dữ liệu không
#>

$ErrorActionPreference = "Stop"

Write-Host "=====================================" -ForegroundColor Cyan
Write-Host "FULL FLOW TEST" -ForegroundColor Cyan
Write-Host "=====================================" -ForegroundColor Cyan
Write-Host ""

# Test Gateway
Write-Host "[1/6] Testing API Gateway..." -ForegroundColor Yellow
try {
    $response = Invoke-RestMethod -Uri "http://localhost:9000/health" -Method GET -TimeoutSec 5
    if ($response.status -eq "UP") {
        Write-Host "  ✓ Gateway is UP" -ForegroundColor Green
    } else {
        Write-Host "  ✗ Gateway status: $($response.status)" -ForegroundColor Red
        exit 1
    }
} catch {
    Write-Host "  ✗ Cannot connect to Gateway" -ForegroundColor Red
    Write-Host "    Start Gateway: cd api-gateway; sbt run" -ForegroundColor Yellow
    exit 1
}

# Test Auth Service
Write-Host ""
Write-Host "[2/6] Testing Auth Service..." -ForegroundColor Yellow
try {
    $response = Invoke-RestMethod -Uri "http://localhost:9002/health" -Method GET -TimeoutSec 5
    if ($response.status -eq "UP") {
        Write-Host "  ✓ Auth Service is UP" -ForegroundColor Green
    }
} catch {
    Write-Host "  ✗ Auth Service is DOWN" -ForegroundColor Red
    Write-Host "    Start Auth: cd auth-service; sbt run" -ForegroundColor Yellow
}

# Test Catalog Service
Write-Host ""
Write-Host "[3/6] Testing Catalog Service..." -ForegroundColor Yellow
try {
    $response = Invoke-RestMethod -Uri "http://localhost:9001/health" -Method GET -TimeoutSec 5
    if ($response.status -eq "UP") {
        Write-Host "  ✓ Catalog Service is UP" -ForegroundColor Green
    }
} catch {
    Write-Host "  ✗ Catalog Service is DOWN" -ForegroundColor Red
    Write-Host "    Start Catalog: cd catalog-service; sbt run" -ForegroundColor Yellow
}

# Test Login through Gateway
Write-Host ""
Write-Host "[4/6] Testing Login..." -ForegroundColor Yellow
try {
    $body = @{
        usernameOrEmail = "admin"
        password = "admin123"
    } | ConvertTo-Json
    
    $response = Invoke-RestMethod -Uri "http://localhost:9000/api/auth/login" `
        -Method POST `
        -Body $body `
        -ContentType "application/json" `
        -TimeoutSec 10
    
    if ($response.accessToken) {
        Write-Host "  ✓ Login successful" -ForegroundColor Green
        Write-Host "    Token: $($response.accessToken.Substring(0, 50))..." -ForegroundColor Gray
        $token = $response.accessToken
        $userId = $response.user.userId
    } else {
        Write-Host "  ✗ No token in response" -ForegroundColor Red
        exit 1
    }
} catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    Write-Host "  ✗ Login failed: $statusCode" -ForegroundColor Red
    Write-Host "    Error: $($_.Exception.Message)" -ForegroundColor Yellow
    exit 1
}

# Test Get Drugs through Gateway with Auth
Write-Host ""
Write-Host "[5/6] Testing GET /api/catalog/drugs..." -ForegroundColor Yellow
try {
    $headers = @{
        "Authorization" = "Bearer $token"
        "X-User-Id" = "$userId"
        "Content-Type" = "application/json"
    }
    
    $response = Invoke-RestMethod -Uri "http://localhost:9000/api/catalog/drugs?page=1&pageSize=5" `
        -Method GET `
        -Headers $headers `
        -TimeoutSec 10
    
    if ($response.items) {
        Write-Host "  ✓ Got drugs data" -ForegroundColor Green
        Write-Host "    Items: $($response.items.Count)" -ForegroundColor Gray
        Write-Host "    Total: $($response.total)" -ForegroundColor Gray
        Write-Host "    First drug: $($response.items[0].drugName)" -ForegroundColor Gray
    } else {
        Write-Host "  ✗ No items in response" -ForegroundColor Red
        Write-Host "    Response: $($response | ConvertTo-Json)" -ForegroundColor Yellow
    }
} catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    Write-Host "  ✗ Failed: $statusCode" -ForegroundColor Red
    
    if ($statusCode -eq 401) {
        Write-Host "    Authentication failed" -ForegroundColor Yellow
    } elseif ($statusCode -eq 404) {
        Write-Host "    Endpoint not found - check Gateway routing" -ForegroundColor Yellow
    } elseif ($statusCode -eq 500) {
        Write-Host "    Server error - check service logs" -ForegroundColor Yellow
    }
}

# Test Frontend
Write-Host ""
Write-Host "[6/6] Testing Frontend..." -ForegroundColor Yellow
try {
    $response = Invoke-WebRequest -Uri "http://localhost:8080/health" -Method GET -TimeoutSec 5
    if ($response.StatusCode -eq 200) {
        Write-Host "  ✓ Frontend is UP" -ForegroundColor Green
    }
} catch {
    Write-Host "  ✗ Frontend is DOWN" -ForegroundColor Red
    Write-Host "    Start Frontend: cd frontend; npm start" -ForegroundColor Yellow
}

Write-Host ""
Write-Host "=====================================" -ForegroundColor Cyan
Write-Host "TEST COMPLETE" -ForegroundColor Cyan
Write-Host "=====================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "Next steps:" -ForegroundColor Yellow
Write-Host "1. Open http://localhost:8080" -ForegroundColor White
Write-Host "2. Login with admin / admin123" -ForegroundColor White
Write-Host "3. Navigate to Danh sách thuốc" -ForegroundColor White
Write-Host "4. Check browser console for errors" -ForegroundColor White
Write-Host ""
