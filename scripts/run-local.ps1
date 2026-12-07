<#
.SYNOPSIS
  Start Consul and the in-scope SOA services directly on the local machine.
.DESCRIPTION
  Does not require Docker or Docker Compose. Each service reads the registration
  address and listen port from the process environment. The default address is
  127.0.0.1 so Consul HTTP health checks remain reachable on Windows.
.EXAMPLE
  .\scripts\run-local.ps1 -ConsulOnly
  .\scripts\run-local.ps1
  .\scripts\run-local.ps1 -AuthPorts 9001,9011 -CatalogPorts 9002
  .\scripts\run-local.ps1 -MonitorFailover
  .\scripts\run-local.ps1 -Stop -StopPort 8500
  .\scripts\run-local.ps1 -Stop
#>

param(
    [string]$ServiceAddress = "127.0.0.1",
    [string]$ConsulAddress = "http://127.0.0.1:8500",
    [ValidateSet("dev", "prod")]
    [string]$Environment = "dev",
    [ValidateRange(256, 8192)]
    [int]$MaxHeapMb = 1024,
    [int[]]$GatewayPorts = @(9000),
    [int[]]$AuthPorts = @(9001),
    [int[]]$CatalogPorts = @(9002),
    [int[]]$InventoryPorts = @(9003),
    [int[]]$PurchasePorts = @(9004),
    [int[]]$SalesPorts = @(9005),
    [int[]]$ReportPorts = @(9006),
    [switch]$Stop,
    [int]$StopPort = 0,
    [switch]$SkipConsul,
    [switch]$ConsulOnly,
    [switch]$StartStub,
    [Alias("AutoFailover")]
    [switch]$MonitorFailover,
    [ValidateRange(1, 60)]
    [int]$FailoverPollSeconds = 5,
    [ValidateRange(1, 10)]
    [int]$FailoverFailureThreshold = 2,
    [ValidateRange(5, 300)]
    [int]$FailoverRetryDelaySeconds = 60
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$PidDir = Join-Path $RepoRoot ".run-local"
$LogDir = Join-Path $RepoRoot "logs"
$ServicesConf = Join-Path $PSScriptRoot "services.conf"
$ConsulExe = Get-Command consul.exe -ErrorAction SilentlyContinue
$SbtCommand = Get-Command sbt.bat -ErrorAction SilentlyContinue

New-Item -ItemType Directory -Path $PidDir -Force | Out-Null
New-Item -ItemType Directory -Path $LogDir -Force | Out-Null

function Stop-PidFile {
    param([string]$PidFile)
    if (-not (Test-Path $PidFile)) { return }
    $instanceId = [System.IO.Path]::GetFileNameWithoutExtension($PidFile)
    $serviceIdFile = "$PidFile.service-id"
    if (Test-Path $serviceIdFile) {
        $instanceId = (Get-Content $serviceIdFile -Raw).Trim()
    }
    if ($instanceId -ne "consul") {
        try {
            Invoke-RestMethod -Method Put -Uri "$ConsulAddress/v1/agent/service/deregister/$instanceId" `
                -TimeoutSec 3 -ErrorAction Stop | Out-Null
            Write-Host "Deregistered $instanceId from Consul."
        } catch {
            Write-Warning "Could not deregister $instanceId from Consul: $($_.Exception.Message)"
        }
    }
    $targetPid = [int](Get-Content $PidFile -Raw)
    $process = Get-Process -Id $targetPid -ErrorAction SilentlyContinue
    if ($process) {
        Stop-Process -Id $targetPid -Force -ErrorAction SilentlyContinue
    }
    Remove-Item $PidFile -Force -ErrorAction SilentlyContinue
    Remove-Item $serviceIdFile -Force -ErrorAction SilentlyContinue
}

function Start-Consul {
    if (-not $ConsulExe) {
        throw "Consul executable was not found. Install Consul and add consul.exe to PATH."
    }
    $existing = $null
    try {
        $existing = Invoke-RestMethod -Uri "$ConsulAddress/v1/status/leader" -TimeoutSec 2 -ErrorAction SilentlyContinue
    } catch {
        $existing = $null
    }
    if ($existing) {
        Write-Host "Consul already running at $ConsulAddress"
        return
    }
    $args = @(
        "agent",
        "-dev",
        "-ui",
        "-client=127.0.0.1",
        "-bind=127.0.0.1"
    )
    $process = Start-Process -FilePath $ConsulExe.Source -ArgumentList $args `
        -WorkingDirectory $RepoRoot `
        -RedirectStandardOutput (Join-Path $LogDir "consul-local.out.log") `
        -RedirectStandardError (Join-Path $LogDir "consul-local.err.log") `
        -PassThru -WindowStyle Hidden
    $process.Id | Set-Content (Join-Path $PidDir "consul.pid")

    $deadline = (Get-Date).AddSeconds(30)
    do {
        try {
            $leader = Invoke-RestMethod -Uri "$ConsulAddress/v1/status/leader" -TimeoutSec 2 -ErrorAction Stop
            if ($leader) {
                Write-Host "Consul ready at $ConsulAddress"
                return
            }
        } catch {}
        Start-Sleep -Seconds 1
    } while ((Get-Date) -lt $deadline)
    throw "Consul did not become ready at $ConsulAddress"
}

function Get-IsolatedInstanceProject {
    param([string]$Name, [int]$Port)

    $buildRoot = Join-Path $PidDir "instance-builds\$Name-$Port"
    $marker = Join-Path $buildRoot ".run-local-generated"
    if (Test-Path $buildRoot) {
        if (-not (Test-Path $marker)) {
            throw "Refusing to overwrite unmanaged instance build directory: $buildRoot"
        }
        Remove-Item -LiteralPath $buildRoot -Recurse -Force
    }

    $sourceProject = Join-Path $RepoRoot $Name
    $instanceProject = Join-Path $buildRoot $Name
    $instanceShared = Join-Path $buildRoot "shared"
    New-Item -ItemType Directory -Path $buildRoot -Force | Out-Null
    New-Item -ItemType Directory -Path $instanceProject -Force | Out-Null
    New-Item -ItemType Directory -Path $instanceShared -Force | Out-Null
    Set-Content -Path $marker -Value "Generated by scripts/run-local.ps1"

    foreach ($sourceRoot in @($sourceProject, (Join-Path $RepoRoot "shared"))) {
        $destinationRoot = if ($sourceRoot -eq $sourceProject) { $instanceProject } else { $instanceShared }
        Get-ChildItem -LiteralPath $sourceRoot -Recurse -File | Where-Object {
            $_.FullName -notmatch '\\(target|logs|\.git|\.bsp|\.metals)\\'
        } | ForEach-Object {
            $relativePath = $_.FullName.Substring($sourceRoot.Length).TrimStart("\")
            $destination = Join-Path $destinationRoot $relativePath
            $destinationDirectory = Split-Path -Parent $destination
            New-Item -ItemType Directory -Path $destinationDirectory -Force | Out-Null
            Copy-Item -LiteralPath $_.FullName -Destination $destination -Force
        }
    }

    return $instanceProject
}

function Start-PlayService {
    param(
        [string]$Name,
        [int[]]$Ports,
        [int]$BasePort,
        [string]$ExtraSbtArgs = ""
    )
    $sourceProjectDir = Join-Path $RepoRoot $Name
    foreach ($port in $Ports) {
        $instanceId = "$Name-$port"
        $pidFile = Join-Path $PidDir "$instanceId.pid"
        $portActive = Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue
        if ($portActive) {
            Write-Host "SKIP ${instanceId}: port $port already listening"
            continue
        }
        $projectDir = if ($port -eq $BasePort) {
            $sourceProjectDir
        } else {
            Get-IsolatedInstanceProject -Name $Name -Port $port
        }
        if (Test-Path $pidFile) {
            Stop-PidFile $pidFile
        }

        $environmentNames = @(
            "SERVICE_ADDRESS", "SERVICE_BIND_ADDRESS", "SERVICE_HOST", "SERVICE_INSTANCE_ID",
            "SERVICE_PORT", "PLAY_HTTP_PORT", "CONSUL_ADDRESS"
        )
        $oldEnvironment = @{}
        foreach ($environmentName in $environmentNames) {
            $oldEnvironment[$environmentName] = [Environment]::GetEnvironmentVariable($environmentName, "Process")
        }
        try {
            $env:SERVICE_ADDRESS = $ServiceAddress
            $env:SERVICE_BIND_ADDRESS = $ServiceAddress
            $env:SERVICE_HOST = ""
            $env:SERVICE_INSTANCE_ID = $instanceId
            $env:SERVICE_PORT = $port
            $env:PLAY_HTTP_PORT = $port
            $env:CONSUL_ADDRESS = $ConsulAddress

            if (-not $SbtCommand) { throw "sbt.bat was not found. Install SBT and add it to PATH." }
            $configResource = "application.$Environment.conf"
            if ($Name -eq "api-gateway" -and $StartStub) {
                $configResource = "application.stub.conf"
            }
            $arguments = "/d /c call `"$($SbtCommand.Source)`" -batch -no-server -Xms128m -Xmx${MaxHeapMb}m -Dconfig.resource=$configResource $ExtraSbtArgs `"run $port`""
            $process = Start-Process -FilePath $env:ComSpec -ArgumentList $arguments `
                -WorkingDirectory $projectDir `
                -RedirectStandardOutput (Join-Path $LogDir "$instanceId.out.log") `
                -RedirectStandardError (Join-Path $LogDir "$instanceId.err.log") `
                -PassThru -WindowStyle Hidden
            $process.Id | Set-Content $pidFile
        }
        finally {
            foreach ($environmentName in $environmentNames) {
                [Environment]::SetEnvironmentVariable($environmentName, $oldEnvironment[$environmentName], "Process")
            }
        }
        Wait-Http -Port $port -Name $instanceId -TimeoutSeconds 180 -LaunchedProcess $process
        $listener = Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction Stop |
            Select-Object -First 1
        $listener.OwningProcess | Set-Content $pidFile
    }
}

function Wait-Http {
    param(
        [int]$Port,
        [string]$Name,
        [int]$TimeoutSeconds = 150,
        [System.Diagnostics.Process]$LaunchedProcess
    )
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        try {
            $response = Invoke-WebRequest -Uri "http://$ServiceAddress`:$Port/health" -UseBasicParsing -TimeoutSec 3
            if ($response.StatusCode -eq 200) {
                Write-Host "READY $Name http://$ServiceAddress`:$Port/health"
                return
            }
        } catch {}
        if ($LaunchedProcess -and $LaunchedProcess.HasExited) {
            $LaunchedProcess.Refresh()
            $exitCode = $LaunchedProcess.ExitCode
            $logPath = Join-Path $LogDir "$Name"
            $logTail = @()
            foreach ($extension in @("err.log", "out.log")) {
                $candidate = "$logPath.$extension"
                if (Test-Path $candidate) {
                    $logTail += Get-Content $candidate -Tail 30
                }
            }
            throw "Process $Name (PID $($LaunchedProcess.Id), exit $exitCode) exited before health check passed on port $Port.`n$($logTail -join [Environment]::NewLine)"
        }
        Start-Sleep -Seconds 2
    } while ((Get-Date) -lt $deadline)
    throw "Timed out waiting for $Name on port $Port"
}

function Test-ConsulAvailable {
    try {
        $leader = Invoke-RestMethod -Uri "$ConsulAddress/v1/status/leader" `
            -TimeoutSec 3 -ErrorAction Stop
        return -not [string]::IsNullOrWhiteSpace([string]$leader)
    } catch {
        Write-Verbose "Consul availability check failed: $($_.Exception.Message)"
        return $false
    }
}

function Test-ConsulInstancePassing {
    param(
        [string]$ServiceName,
        [int]$Port
    )

    $instances = @(Invoke-RestMethod `
        -Uri "$ConsulAddress/v1/health/service/$ServiceName`?passing=true" `
        -TimeoutSec 3 -ErrorAction Stop)
    return @($instances | Where-Object {
        $_.Service -and [int]$_.Service.Port -eq $Port
    }).Count -gt 0
}

function Test-ServiceInstanceHealthy {
    param(
        [string]$ServiceName,
        [int]$Port
    )

    try {
        $response = Invoke-WebRequest `
            -Uri "http://$ServiceAddress`:$Port/health" `
            -UseBasicParsing -TimeoutSec 3 -ErrorAction Stop
        if ($response.StatusCode -ne 200) {
            return $false
        }
    } catch {
        Write-Verbose "$ServiceName on port $Port health check failed: $($_.Exception.Message)"
        return $false
    }

    try {
        return Test-ConsulInstancePassing -ServiceName $ServiceName -Port $Port
    } catch {
        Write-Verbose "$ServiceName on port $Port is not registered as passing: $($_.Exception.Message)"
        return $false
    }
}

function Wait-ConsulInstancePassing {
    param(
        [string]$ServiceName,
        [int]$Port,
        [int]$TimeoutSeconds = 60
    )

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        if (Test-ServiceInstanceHealthy -ServiceName $ServiceName -Port $Port) {
            Write-Host "REGISTERED $ServiceName on port $Port is passing in Consul"
            return
        }
        Start-Sleep -Seconds 2
    } while ((Get-Date) -lt $deadline)

    throw "$ServiceName on port $Port did not become passing in Consul within $TimeoutSeconds seconds."
}

function Watch-ServiceFailover {
    $requestedPorts = @()
    foreach ($ports in @($AuthPorts, $CatalogPorts, $InventoryPorts, $PurchasePorts, $SalesPorts, $ReportPorts)) {
        $requestedPorts += $ports
    }

    $targets = @(
        Get-Content -LiteralPath $ServicesConf |
            Where-Object { $_ -notmatch "^#" -and $_.Trim() -ne "" } |
            ForEach-Object {
                $parts = $_ -split '\|'
                if ($parts.Count -lt 6 -or $parts[0].Trim() -in @("GATEWAY", "FRONTEND", "CONSUL")) {
                    return
                }

                $primaryPort = 0
                $backupPort = 0
                if (-not [int]::TryParse($parts[3].Trim(), [ref]$primaryPort) -or
                    -not [int]::TryParse($parts[5].Trim(), [ref]$backupPort) -or
                    $primaryPort -le 0 -or $backupPort -le 0) {
                    throw "Invalid primary/backup port in ${ServicesConf}: $_"
                }
                if ($requestedPorts -contains $primaryPort) {
                    [PSCustomObject]@{
                        ProjectName = $parts[0].Trim().ToLowerInvariant() + "-service"
                        ServiceName = $parts[1].Trim()
                        PrimaryPort = $primaryPort
                        BackupPort = $backupPort
                    }
                }
            }
    )

    if ($targets.Count -eq 0) {
        throw "Failover monitoring requires at least one configured primary service port."
    }

    $failureCounts = @{}
    $retryAfter = @{}
    $reportedBackup = @{}
    $consulUnavailable = $false
    Write-Host "Failover monitor active. Poll: ${FailoverPollSeconds}s; consecutive failures: $FailoverFailureThreshold."
    Write-Host "Press Ctrl+C to stop monitoring; already started services will remain running."

    while ($true) {
        if (-not (Test-ConsulAvailable)) {
            if (-not $consulUnavailable) {
                Write-Warning "Consul is unavailable. Failover launch is paused because new instances cannot register."
                $consulUnavailable = $true
            }
            Start-Sleep -Seconds $FailoverPollSeconds
            continue
        }
        if ($consulUnavailable) {
            Write-Host "Consul is reachable again; failover monitoring resumed."
            $consulUnavailable = $false
        }

        foreach ($target in $targets) {
            $key = $target.ServiceName
            try {
                $primaryHealthy = Test-ServiceInstanceHealthy `
                    -ServiceName $target.ServiceName -Port $target.PrimaryPort
                $backupHealthy = Test-ServiceInstanceHealthy `
                    -ServiceName $target.ServiceName -Port $target.BackupPort
            } catch {
                Write-Warning "Could not inspect $($target.ServiceName) in Consul: $($_.Exception.Message)"
                continue
            }

            if ($primaryHealthy) {
                if ($reportedBackup.ContainsKey($key)) {
                    Write-Host "$($target.ServiceName) primary is healthy again; keeping the passing backup registered."
                    $reportedBackup.Remove($key)
                }
                $failureCounts[$key] = 0
                $retryAfter.Remove($key)
                continue
            }

            if ($backupHealthy) {
                if (-not $reportedBackup.ContainsKey($key)) {
                    Write-Warning "$($target.ServiceName) primary port $($target.PrimaryPort) is unhealthy; backup port $($target.BackupPort) is passing and serving as failover."
                    $reportedBackup[$key] = $true
                }
                $failureCounts[$key] = 0
                continue
            }

            if (-not $failureCounts.ContainsKey($key)) {
                $failureCounts[$key] = 0
            }
            $failureCounts[$key]++
            if ($failureCounts[$key] -lt $FailoverFailureThreshold) {
                Write-Verbose "$($target.ServiceName) primary failure $($failureCounts[$key])/$FailoverFailureThreshold."
                continue
            }

            if ($retryAfter.ContainsKey($key) -and (Get-Date) -lt $retryAfter[$key]) {
                continue
            }

            $backupListener = Get-NetTCPConnection -State Listen `
                -LocalPort $target.BackupPort -ErrorAction SilentlyContinue |
                Select-Object -First 1
            if ($backupListener) {
                Write-Warning "$($target.ServiceName) backup port $($target.BackupPort) is occupied but not healthy; refusing to terminate an unmanaged process."
                $retryAfter[$key] = (Get-Date).AddSeconds($FailoverRetryDelaySeconds)
                continue
            }

            Write-Warning "$($target.ServiceName) primary is unhealthy for $($failureCounts[$key]) checks; starting backup on port $($target.BackupPort)."
            try {
                Start-PlayService -Name $target.ProjectName `
                    -Ports @($target.BackupPort) -BasePort $target.PrimaryPort
                Wait-ConsulInstancePassing -ServiceName $target.ServiceName `
                    -Port $target.BackupPort
                Write-Host "FAILOVER READY $($target.ServiceName) on port $($target.BackupPort); Gateway will use passing instances from Consul."
                $reportedBackup[$key] = $true
                $failureCounts[$key] = 0
                $retryAfter.Remove($key)
            } catch {
                Write-Warning "Could not start a healthy $($target.ServiceName) backup: $($_.Exception.Message)"
                $retryAfter[$key] = (Get-Date).AddSeconds($FailoverRetryDelaySeconds)
            }
        }

        Start-Sleep -Seconds $FailoverPollSeconds
    }
}

if ($Stop) {
    if ($StopPort -eq 8500) {
        $pidFile = Join-Path $PidDir "consul.pid"
        if (Test-Path $pidFile) {
            Stop-PidFile $pidFile
            Write-Host "Stopped local Consul."
        } else {
            Write-Host "No managed Consul PID file found."
        }
    } elseif ($StopPort -gt 0) {
        $pidFile = Get-ChildItem $PidDir -Filter "*.pid" -ErrorAction SilentlyContinue |
            Where-Object { $_.BaseName -match "-$StopPort$" } |
            Select-Object -First 1
        if ($pidFile) {
            Stop-PidFile $pidFile.FullName
            Write-Host "Stopped local instance on port $StopPort."
        } else {
            Write-Host "No PID file found for port $StopPort."
        }
    } else {
        Get-ChildItem $PidDir -Filter "*.pid" -ErrorAction SilentlyContinue |
            Sort-Object @{ Expression = { if ($_.BaseName -eq "consul") { 1 } else { 0 } } } |
            ForEach-Object {
            Stop-PidFile $_.FullName
        }
        Write-Host "Stopped local SOA processes."
    }
    exit 0
}

if ($ConsulOnly) {
    if ($SkipConsul) {
        throw "-ConsulOnly cannot be combined with -SkipConsul."
    }
    if ($Environment -ne "dev") {
        throw "-ConsulOnly starts a local Consul dev agent and only supports -Environment dev."
    }
    Start-Consul
    Write-Host "Consul is running at $ConsulAddress; no SOA services were started."
    exit 0
}

if ($StartStub -and $Environment -ne "dev") {
    throw "The gateway stub is a local development fixture; use -Environment dev."
}
if ($GatewayPorts.Count -ne 1 -or $GatewayPorts[0] -ne 9000) {
    throw "Only the main Gateway instance on port 9000 is supported."
}
if ([string]::IsNullOrWhiteSpace($env:JWT_SECRET) -or
        [Text.Encoding]::UTF8.GetByteCount($env:JWT_SECRET) -lt 32) {
    throw "Set JWT_SECRET to a secret of at least 32 bytes before starting services."
}
if ([string]::IsNullOrWhiteSpace($env:JWT_ISSUER) -or [string]::IsNullOrWhiteSpace($env:JWT_AUDIENCE)) {
    throw "Set both JWT_ISSUER and JWT_AUDIENCE before starting services."
}
if ([string]::IsNullOrWhiteSpace($env:APPLICATION_SECRET) -or
        [Text.Encoding]::UTF8.GetByteCount($env:APPLICATION_SECRET) -lt 32) {
    throw "Set APPLICATION_SECRET to a secret of at least 32 bytes before starting services."
}
if ($env:JWT_SECRET -ceq $env:APPLICATION_SECRET) {
    throw "JWT_SECRET and APPLICATION_SECRET must be different values."
}
if ([string]::IsNullOrWhiteSpace($env:SALES_INVENTORY_SERVICE_TOKEN) -or
        [Text.Encoding]::UTF8.GetByteCount($env:SALES_INVENTORY_SERVICE_TOKEN) -lt 32) {
    throw "Set SALES_INVENTORY_SERVICE_TOKEN to a distinct secret of at least 32 bytes before starting services."
}
if ($env:SALES_INVENTORY_SERVICE_TOKEN -ceq $env:JWT_SECRET -or
        $env:SALES_INVENTORY_SERVICE_TOKEN -ceq $env:APPLICATION_SECRET -or
        $env:SALES_INVENTORY_SERVICE_TOKEN -ceq $env:AUDIT_SERVICE_TOKEN) {
    throw "SALES_INVENTORY_SERVICE_TOKEN must differ from JWT_SECRET, APPLICATION_SECRET, and AUDIT_SERVICE_TOKEN."
}
if ([string]::IsNullOrWhiteSpace($env:DATABASE_URL) -or
        [string]::IsNullOrWhiteSpace($env:DATABASE_USER) -or
        [string]::IsNullOrWhiteSpace($env:DATABASE_PASSWORD)) {
    throw "Set DATABASE_URL, DATABASE_USER, and DATABASE_PASSWORD before starting services."
}
if ($Environment -eq "dev" -and
        ([string]::IsNullOrWhiteSpace($env:SEED_ADMIN_PASSWORD) -or
         [string]::IsNullOrWhiteSpace($env:SEED_WAREHOUSE_PASSWORD) -or
         [string]::IsNullOrWhiteSpace($env:SEED_PHARMACIST_PASSWORD))) {
    throw "Set SEED_ADMIN_PASSWORD, SEED_WAREHOUSE_PASSWORD, and SEED_PHARMACIST_PASSWORD for the development seeder."
}
if ($StartStub -and (Get-NetTCPConnection -State Listen -LocalPort 9000 -ErrorAction SilentlyContinue)) {
    throw "Stop Gateway port 9000 before starting with -StartStub so the stub route profile is loaded."
}

if (-not $SkipConsul) {
    Start-Consul
    Start-Sleep -Seconds 3
}

Start-PlayService -Name "auth-service" -Ports $AuthPorts -BasePort 9001
Start-PlayService -Name "catalog-service" -Ports $CatalogPorts -BasePort 9002
Start-PlayService -Name "inventory-service" -Ports $InventoryPorts -BasePort 9003
Start-PlayService -Name "purchase-service" -Ports $PurchasePorts -BasePort 9004
Start-PlayService -Name "sales-service" -Ports $SalesPorts -BasePort 9005
Start-PlayService -Name "report-service" -Ports $ReportPorts -BasePort 9006
Start-PlayService -Name "api-gateway" -Ports $GatewayPorts -BasePort 9000

foreach ($port in $GatewayPorts) { Wait-Http -Port $port -Name "api-gateway" }

if ($StartStub) {
    $stubPort = 9100
    if (Get-NetTCPConnection -State Listen -LocalPort $stubPort -ErrorAction SilentlyContinue) {
        Write-Host "SKIP gateway-stub: port $stubPort already listening"
    } else {
        $process = Start-Process -FilePath "powershell.exe" `
            -ArgumentList "-NoProfile -ExecutionPolicy Bypass -File `"$RepoRoot\tests\gateway-stub\StubService.ps1`" -Port $stubPort -ConsulAddress $ConsulAddress -ServiceAddress $ServiceAddress" `
            -WorkingDirectory $RepoRoot `
            -RedirectStandardOutput (Join-Path $LogDir "gateway-stub.out.log") `
            -RedirectStandardError (Join-Path $LogDir "gateway-stub.err.log") `
            -PassThru -WindowStyle Hidden
        $stubPidFile = Join-Path $PidDir "gateway-stub-$stubPort.pid"
        $process.Id | Set-Content $stubPidFile
        "gateway-stub-$ServiceAddress-$stubPort" |
            Set-Content "$stubPidFile.service-id"
        Wait-Http -Port $stubPort -Name "gateway-stub" -TimeoutSeconds 15 -LaunchedProcess $process
    }
}

Write-Host "Local SOA started. PIDs: $PidDir"
if ($MonitorFailover) {
    Watch-ServiceFailover
}
