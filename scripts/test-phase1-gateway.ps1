param(
    [string]$GatewayBaseUrl = "http://127.0.0.1:9000",
    [string]$JwtSecret = $env:JWT_SECRET,
    [string]$JwtIssuer = $env:JWT_ISSUER,
    [string]$JwtAudience = $env:JWT_AUDIENCE,
    [switch]$CheckStub,
    [switch]$CheckRoundRobin,
    [string]$RoundRobinPath = "/api/inventory/lots",
    [ValidateRange(1, 2)]
    [int]$ExpectedInstances = 2,
    [switch]$CheckUnavailable
)

$ErrorActionPreference = "Stop"
$GatewayBaseUrl = $GatewayBaseUrl.TrimEnd("/")
Add-Type -AssemblyName System.Net.Http
$script:HttpClient = [System.Net.Http.HttpClient]::new()

if ([string]::IsNullOrWhiteSpace($JwtSecret)) {
    throw "Set JWT_SECRET to the secret configured for Auth and Gateway."
}
if ([Text.Encoding]::UTF8.GetByteCount($JwtSecret) -lt 32) {
    throw "JWT_SECRET must be at least 32 bytes."
}
if ([string]::IsNullOrWhiteSpace($JwtIssuer) -or [string]::IsNullOrWhiteSpace($JwtAudience)) {
    throw "Set JWT_ISSUER and JWT_AUDIENCE to the values configured for Auth and Gateway."
}

function ConvertTo-Base64Url {
    param([byte[]]$Bytes)
    return [Convert]::ToBase64String($Bytes).TrimEnd("=").Replace("+", "-").Replace("/", "_")
}

function New-TestToken {
    param([string]$Role)
    $now = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    $header = ConvertTo-Base64Url ([Text.Encoding]::UTF8.GetBytes('{"alg":"HS256","typ":"JWT"}'))
    $payloadJson = @{
        sub = "42"
        userId = 42
        role = $Role
        branch_ids = @(1)
        current_branch_id = 1
        iss = $JwtIssuer
        aud = $JwtAudience
        iat = $now
        exp = $now + 300
    } | ConvertTo-Json -Compress
    $payload = ConvertTo-Base64Url ([Text.Encoding]::UTF8.GetBytes($payloadJson))
    $unsignedToken = "$header.$payload"
    $hmac = [Security.Cryptography.HMACSHA256]::new([Text.Encoding]::UTF8.GetBytes($JwtSecret))
    try {
        $signature = ConvertTo-Base64Url ($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($unsignedToken)))
    }
    finally {
        $hmac.Dispose()
    }
    return "$unsignedToken.$signature"
}

function Invoke-GatewayRequest {
    param(
        [string]$Method,
        [string]$Path,
        [hashtable]$Headers = @{},
        [string]$Body
    )
    $request = [System.Net.Http.HttpRequestMessage]::new(
        [System.Net.Http.HttpMethod]::new($Method),
        "$GatewayBaseUrl$Path")
    $response = $null
    try {
        if ($PSBoundParameters.ContainsKey("Body")) {
            $request.Content = [System.Net.Http.StringContent]::new($Body, [Text.Encoding]::UTF8)
        }
        foreach ($header in $Headers.GetEnumerator()) {
            if ($header.Key -ieq "Content-Type") {
                if ($null -eq $request.Content) {
                    $request.Content = [System.Net.Http.StringContent]::new("")
                }
                $request.Content.Headers.ContentType =
                    [System.Net.Http.Headers.MediaTypeHeaderValue]::Parse($header.Value)
            } else {
                $null = $request.Headers.TryAddWithoutValidation($header.Key, [string]$header.Value)
            }
        }
        $response = $script:HttpClient.SendAsync($request).GetAwaiter().GetResult()
        $responseHeaders = @{}
        foreach ($header in $response.Headers) {
            $responseHeaders[$header.Key] = $header.Value -join ", "
        }
        if ($response.Content) {
            foreach ($header in $response.Content.Headers) {
                $responseHeaders[$header.Key] = $header.Value -join ", "
            }
            $content = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        } else {
            $content = ""
        }
        return [pscustomobject]@{
            Status = [int]$response.StatusCode
            Headers = $responseHeaders
            Content = $content
        }
    } finally {
        if ($response) {
            $response.Dispose()
        }
        $request.Dispose()
    }
}

function Assert-Envelope {
    param(
        [pscustomobject]$Response,
        [int]$Status,
        [string]$Code,
        [string]$RequestId
    )
    if ($Response.Status -ne $Status) {
        throw "Expected HTTP $Status, received $($Response.Status): $($Response.Content)"
    }
    $body = $Response.Content | ConvertFrom-Json
    $keys = @($body.PSObject.Properties.Name | Sort-Object)
    if ($body.success -ne $false -or $body.code -ne $Code -or $body.requestId -ne $RequestId `
            -or [string]::IsNullOrWhiteSpace($body.message) `
            -or ($keys -join ",") -ne "code,message,requestId,success") {
        throw "Unexpected HTTP $($Response.Status) error envelope for request $RequestId`: $($Response.Content)"
    }
    return $body
}

function Write-Pass {
    param([string]$Message)
    Write-Output "PASS $Message"
}

$health = Invoke-GatewayRequest -Method "GET" -Path "/health"
if ($health.Status -ne 200) {
    throw "Gateway health failed with HTTP $($health.Status)."
}
Write-Pass "Gateway /health HTTP 200"

$adminToken = New-TestToken -Role "AD"
$warehouseToken = New-TestToken -Role "WH"

if ($CheckUnavailable) {
    $unavailable = Invoke-GatewayRequest -Method "GET" -Path $RoundRobinPath `
        -Headers @{
            Authorization = "Bearer $adminToken"
            "X-Request-Id" = "phase1-no-instances"
        }
    $null = Assert-Envelope -Response $unavailable -Status 503 `
        -Code "SERVICE_UNAVAILABLE" -RequestId "phase1-no-instances"
    Write-Pass "all instances unavailable HTTP 503 SERVICE_UNAVAILABLE"
    exit 0
}

$prefixes = @(
    @{ Path = "/api/auth"; Service = "auth-service" },
    @{ Path = "/api/catalog"; Service = "catalog-service" },
    @{ Path = "/api/purchase"; Service = "purchase-service" },
    @{ Path = "/api/inventory"; Service = "inventory-service" },
    @{ Path = "/api/sales"; Service = "sales-service" }
)

foreach ($prefix in $prefixes) {
    $requestId = "phase1-" + $prefix.Service
    $response = Invoke-GatewayRequest -Method "GET" `
        -Path "$($prefix.Path)/__phase1_probe__" `
        -Headers @{
            Authorization = "Bearer $adminToken"
            "X-Request-Id" = $requestId
        }
    $body = Assert-Envelope -Response $response -Status 404 -Code "UPSTREAM_NOT_FOUND" -RequestId $requestId
    $servedBy = $response.Headers["X-Served-By"]
    if ([string]::IsNullOrWhiteSpace($servedBy) -or -not $servedBy.StartsWith("$($prefix.Service)-")) {
        throw "Expected $($prefix.Service) behind $($prefix.Path); X-Served-By was '$servedBy'."
    }
    Write-Pass "$($prefix.Path) -> $servedBy HTTP 404/$($body.code)"
}

$unauthorized = Invoke-GatewayRequest -Method "GET" -Path "/api/inventory/lots" `
    -Headers @{ "X-Request-Id" = "phase1-no-token" }
$null = Assert-Envelope -Response $unauthorized -Status 401 -Code "UNAUTHORIZED" -RequestId "phase1-no-token"
Write-Pass "no token HTTP 401 UNAUTHORIZED"

$wrongRole = Invoke-GatewayRequest -Method "GET" `
    -Path "/api/users" `
    -Headers @{
        Authorization = "Bearer $warehouseToken"
        "X-Request-Id" = "phase1-wrong-role"
    }
$null = Assert-Envelope -Response $wrongRole -Status 403 -Code "FORBIDDEN" -RequestId "phase1-wrong-role"
Write-Pass "wrong role HTTP 403 FORBIDDEN"

$wrongBranch = Invoke-GatewayRequest -Method "GET" -Path "/api/inventory/lots" `
    -Headers @{
        Authorization = "Bearer $adminToken"
        "X-Branch-Id" = "999"
        "X-Request-Id" = "phase1-wrong-branch"
    }
$null = Assert-Envelope -Response $wrongBranch -Status 403 -Code "BRANCH_FORBIDDEN" -RequestId "phase1-wrong-branch"
Write-Pass "unassigned X-Branch-Id HTTP 403 BRANCH_FORBIDDEN"

$notFound = Invoke-GatewayRequest -Method "GET" -Path "/api/not-configured" `
    -Headers @{ "X-Request-Id" = "phase1-no-route" }
$null = Assert-Envelope -Response $notFound -Status 404 -Code "ROUTE_NOT_FOUND" -RequestId "phase1-no-route"
Write-Pass "unconfigured route HTTP 404 ROUTE_NOT_FOUND"

if ($CheckRoundRobin) {
    $servedByList = @()
    for ($index = 1; $index -le 10; $index++) {
        $requestId = "phase1-instance-$index"
        $response = Invoke-GatewayRequest -Method "GET" -Path $RoundRobinPath `
            -Headers @{
                Authorization = "Bearer $adminToken"
                "X-Request-Id" = $requestId
            }
        $servedBy = $response.Headers["X-Served-By"]
        if ($response.Status -lt 200 -or $response.Status -ge 300 `
                -or [string]::IsNullOrWhiteSpace($servedBy) `
                -or -not $servedBy.StartsWith("inventory-service-")) {
            throw "Request $index failed: HTTP $($response.Status), X-Served-By '$servedBy'."
        }
        $servedByList += $servedBy
        Write-Output "ROUND-ROBIN $index HTTP $($response.Status) $servedBy"
    }

    $distinctInstances = @($servedByList | Sort-Object -Unique)
    if ($distinctInstances.Count -ne $ExpectedInstances) {
        throw "Expected $ExpectedInstances inventory instance(s), received $($distinctInstances.Count): $($distinctInstances -join ', ')."
    }
    if ($ExpectedInstances -eq 2) {
        for ($index = 1; $index -lt $servedByList.Count; $index++) {
            if ($servedByList[$index] -eq $servedByList[$index - 1]) {
                throw "Requests $index and $($index + 1) were not served in round-robin order."
            }
        }
        $counts = @($servedByList | Group-Object | Select-Object -ExpandProperty Count)
        if ([Math]::Abs($counts[0] - $counts[1]) -gt 1) {
            throw "The 10 requests were not evenly distributed: $($distinctInstances -join ', ')."
        }
        Write-Pass "10 requests alternated across both Inventory instances"
    }
    else {
        Write-Pass "10 requests succeeded on the remaining Inventory instance"
    }
}

if ($CheckStub) {
    $stub = Invoke-GatewayRequest -Method "GET" -Path "/api/stub/probe" `
        -Headers @{
            Authorization = "Bearer $adminToken"
            "X-Request-Id" = "phase1-stub"
        }
    if ($stub.Status -ne 200 -or $stub.Headers["X-Served-By"] -notlike "gateway-stub-*") {
        throw "Stub through Gateway failed: HTTP $($stub.Status), served by '$($stub.Headers["X-Served-By"])'."
    }
    Write-Pass "stub /api/stub/probe HTTP 200 via $($stub.Headers["X-Served-By"])"
}
