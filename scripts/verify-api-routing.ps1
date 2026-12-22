#!/usr/bin/env pwsh
<#
.SYNOPSIS
    Verify API routing giữa Frontend, API Gateway, và các microservices

.DESCRIPTION
    Script này kiểm tra xem routing path có khớp nhau không giữa:
    - Frontend API client (api.js)
    - API Gateway routing config (application.conf)
    - Microservice routes (conf/routes)

.EXAMPLE
    .\scripts\verify-api-routing.ps1
#>

$ErrorActionPreference = "Stop"

Write-Host "=====================================" -ForegroundColor Cyan
Write-Host "API ROUTING VERIFICATION" -ForegroundColor Cyan
Write-Host "=====================================" -ForegroundColor Cyan
Write-Host ""

# Test Gateway health
Write-Host "[1/5] Checking API Gateway..." -ForegroundColor Yellow
try {
    $gatewayHealth = Invoke-RestMethod -Uri "http://localhost:9000/health" -Method GET -TimeoutSec 5
    if ($gatewayHealth.status -eq "UP") {
        Write-Host "  ✓ API Gateway is UP" -ForegroundColor Green
    } else {
        Write-Host "  ✗ API Gateway status: $($gatewayHealth.status)" -ForegroundColor Red
        exit 1
    }
} catch {
    Write-Host "  ✗ Cannot connect to API Gateway at http://localhost:9000" -ForegroundColor Red
    Write-Host "    Please start API Gateway first: cd api-gateway && sbt run" -ForegroundColor Yellow
    exit 1
}

# Test services through Gateway
Write-Host ""
Write-Host "[2/5] Testing Catalog Service routing..." -ForegroundColor Yellow

# Catalog: GET /api/catalog/drugs
try {
    $response = Invoke-WebRequest -Uri "http://localhost:9000/api/catalog/drugs?page=1&pageSize=1" `
        -Method GET -Headers @{
            "Authorization" = "Bearer fake-token-for-test"
            "X-User-Id" = "1"
        } -UseBasicParsing -TimeoutSec 5
    
    if ($response.StatusCode -eq 200 -or $response.StatusCode -eq 401) {
        Write-Host "  ✓ Catalog routing works (Status: $($response.StatusCode))" -ForegroundColor Green
    } else {
        Write-Host "  ? Catalog routing returned unexpected status: $($response.StatusCode)" -ForegroundColor Yellow
    }
} catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    if ($statusCode -eq 401) {
        Write-Host "  ✓ Catalog routing works (Auth required as expected)" -ForegroundColor Green
    } elseif ($statusCode -eq 404) {
        Write-Host "  ✗ Catalog routing failed: 404 Not Found" -ForegroundColor Red
        Write-Host "    URL: http://localhost:9000/api/catalog/drugs" -ForegroundColor Yellow
        Write-Host "    This means Gateway cannot route to catalog-service" -ForegroundColor Yellow
    } else {
        Write-Host "  ? Catalog routing returned status: $statusCode" -ForegroundColor Yellow
    }
}

# Purchase: GET /api/purchase/purchase-orders
Write-Host ""
Write-Host "[3/5] Testing Purchase Service routing..." -ForegroundColor Yellow
try {
    $response = Invoke-WebRequest -Uri "http://localhost:9000/api/purchase/purchase-orders?page=1&pageSize=1" `
        -Method GET -Headers @{
            "Authorization" = "Bearer fake-token-for-test"
            "X-User-Id" = "1"
        } -UseBasicParsing -TimeoutSec 5
    
    if ($response.StatusCode -eq 200 -or $response.StatusCode -eq 401) {
        Write-Host "  ✓ Purchase routing works (Status: $($response.StatusCode))" -ForegroundColor Green
    } else {
        Write-Host "  ? Purchase routing returned unexpected status: $($response.StatusCode)" -ForegroundColor Yellow
    }
} catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    if ($statusCode -eq 401) {
        Write-Host "  ✓ Purchase routing works (Auth required as expected)" -ForegroundColor Green
    } elseif ($statusCode -eq 404) {
        Write-Host "  ✗ Purchase routing failed: 404 Not Found" -ForegroundColor Red
    } else {
        Write-Host "  ? Purchase routing returned status: $statusCode" -ForegroundColor Yellow
    }
}

# Sales: GET /api/sales/shifts
Write-Host ""
Write-Host "[4/5] Testing Sales Service routing..." -ForegroundColor Yellow
try {
    $response = Invoke-WebRequest -Uri "http://localhost:9000/api/sales/shifts/current" `
        -Method GET -Headers @{
            "Authorization" = "Bearer fake-token-for-test"
            "X-User-Id" = "1"
            "X-Branch-Id" = "1"
        } -UseBasicParsing -TimeoutSec 5
    
    if ($response.StatusCode -eq 200 -or $response.StatusCode -eq 401) {
        Write-Host "  ✓ Sales routing works (Status: $($response.StatusCode))" -ForegroundColor Green
    } else {
        Write-Host "  ? Sales routing returned unexpected status: $($response.StatusCode)" -ForegroundColor Yellow
    }
} catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    if ($statusCode -eq 401) {
        Write-Host "  ✓ Sales routing works (Auth required as expected)" -ForegroundColor Green
    } elseif ($statusCode -eq 404) {
        Write-Host "  ✗ Sales routing failed: 404 Not Found" -ForegroundColor Red
    } else {
        Write-Host "  ? Sales routing returned status: $statusCode" -ForegroundColor Yellow
    }
}

# Auth: POST /api/auth/login (public endpoint)
Write-Host ""
Write-Host "[5/5] Testing Auth Service routing..." -ForegroundColor Yellow
try {
    $body = @{
        usernameOrEmail = "test"
        password = "test"
    } | ConvertTo-Json
    
    $response = Invoke-WebRequest -Uri "http://localhost:9000/api/auth/login" `
        -Method POST `
        -Body $body `
        -ContentType "application/json" `
        -UseBasicParsing -TimeoutSec 5
    
    if ($response.StatusCode -eq 200 -or $response.StatusCode -eq 400 -or $response.StatusCode -eq 401) {
        Write-Host "  ✓ Auth routing works (Status: $($response.StatusCode))" -ForegroundColor Green
    } else {
        Write-Host "  ? Auth routing returned unexpected status: $($response.StatusCode)" -ForegroundColor Yellow
    }
} catch {
    $statusCode = $_.Exception.Response.StatusCode.value__
    if ($statusCode -eq 400 -or $statusCode -eq 401 -or $statusCode -eq 404) {
        # 400/401 means routing works, just credentials are wrong
        # 404 means endpoint not found
        if ($statusCode -eq 404) {
            Write-Host "  ✗ Auth routing failed: 404 Not Found" -ForegroundColor Red
        } else {
            Write-Host "  ✓ Auth routing works (Invalid credentials as expected)" -ForegroundColor Green
        }
    } else {
        Write-Host "  ? Auth routing returned status: $statusCode" -ForegroundColor Yellow
    }
}

Write-Host ""
Write-Host "=====================================" -ForegroundColor Cyan
Write-Host "VERIFICATION COMPLETE" -ForegroundColor Cyan
Write-Host "=====================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "Next steps:" -ForegroundColor Yellow
Write-Host "1. If any test failed, check Gateway logs: tail -f api-gateway/logs/application.log" -ForegroundColor White
Write-Host "2. If routing works but returns 401, that's expected - authentication is required" -ForegroundColor White
Write-Host "3. Test with real credentials in browser: http://localhost:8080" -ForegroundColor White
Write-Host ""
