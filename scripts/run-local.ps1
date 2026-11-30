<#
.SYNOPSIS
  Start Consul and the in-scope SOA services directly on the local machine.
.DESCRIPTION
  Does not require Docker or Docker Compose. Each service reads the registration
  address and listen port from the process environment. The default address is
  127.0.0.1 so Consul HTTP health checks remain reachable on Windows.
.EXAMPLE
  .\scripts\run-local.ps1
  .\scripts\run-local.ps1 -AuthPorts 9001,9011 -CatalogPorts 9002
  .\scripts\run-local.ps1 -Stop
#>

param(
    [string]$ServiceAddress = "127.0.0.1",
    [string]$ConsulAddress = "http://127.0.0.1:8500",
    [int[]]$GatewayPorts = @(9000),
    [int[]]$AuthPorts = @(9001),
    [int[]]$CatalogPorts = @(9002),
    [int[]]$InventoryPorts = @(9003),
    [int[]]$PurchasePorts = @(9004),
    [int[]]$SalesPorts = @(9005),
    [switch]$Stop,
    [int]$StopPort = 0,
    [switch]$SkipConsul,
    [switch]$StartStub
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$PidDir = Join-Path $RepoRoot ".run-local"
$LogDir = Join-Path $RepoRoot "logs"
$ConsulDataDir = Join-Path $env:TEMP "pharmacy-consul-local"
$ConsulExe = Get-Command consul.exe -ErrorAction SilentlyContinue
$JavaExe = Get-Command java.exe -ErrorAction SilentlyContinue
$SbtLaunchCandidates = @(
    "D:\bin\sbt-launch.jar",
    (Join-Path (Split-Path (Get-Command sbt.bat -ErrorAction SilentlyContinue).Source) "sbt-launch.jar")
)
$SbtLaunchJar = $SbtLaunchCandidates | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1

New-Item -ItemType Directory -Path $PidDir -Force | Out-Null
New-Item -ItemType Directory -Path $LogDir -Force | Out-Null

function Stop-PidFile {
    param([string]$PidFile)
    if (-not (Test-Path $PidFile)) { return }
    $targetPid = [int](Get-Content $PidFile -Raw)
    $process = Get-Process -Id $targetPid -ErrorAction SilentlyContinue
    if ($process) {
        Stop-Process -Id $targetPid -Force -ErrorAction SilentlyContinue
    }
    Remove-Item $PidFile -Force -ErrorAction SilentlyContinue
}

function Start-Consul {
    New-Item -ItemType Directory -Path $ConsulDataDir -Force | Out-Null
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
        "-bind=127.0.0.1",
        "-data-dir=$ConsulDataDir"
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

function Start-PlayService {
    param(
        [string]$Name,
        [int[]]$Ports,
        [string]$ExtraSbtArgs = ""
    )
    $projectDir = Join-Path $RepoRoot $Name
    foreach ($port in $Ports) {
        $instanceId = "$Name-$port"
        $pidFile = Join-Path $PidDir "$instanceId.pid"
        $portActive = Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue
        if ($portActive) {
            Write-Host "SKIP ${instanceId}: port $port already listening"
            continue
        }
        if (Test-Path $pidFile) {
            Stop-PidFile $pidFile
        }

        $oldAddress = $env:SERVICE_ADDRESS
        $oldHost = $env:SERVICE_HOST
        $oldInstance = $env:SERVICE_INSTANCE_ID
        $oldPort = $env:SERVICE_PORT
        $oldPlayPort = $env:PLAY_HTTP_PORT
        $oldConsulAddress = $env:CONSUL_ADDRESS
        $env:SERVICE_ADDRESS = $ServiceAddress
        $env:SERVICE_HOST = ""
        $env:SERVICE_INSTANCE_ID = $instanceId
        $env:SERVICE_PORT = $port
        $env:PLAY_HTTP_PORT = $port
        $env:CONSUL_ADDRESS = $ConsulAddress

        if (-not $JavaExe) { throw "Java executable was not found in PATH." }
        if (-not $SbtLaunchJar) { throw "sbt-launch.jar was not found. Set/install SBT in PATH." }
        $arguments = "-Dsbt.server.autostart=false -jar `"$SbtLaunchJar`" -batch -Dservice.address=$ServiceAddress -Dservice.host=$ServiceAddress -Dservice.port=$port -Dservice.instance.id=$instanceId $ExtraSbtArgs `"run $port`""
        $process = Start-Process -FilePath $JavaExe.Source -ArgumentList $arguments `
            -WorkingDirectory $projectDir `
            -RedirectStandardOutput (Join-Path $LogDir "$instanceId.out.log") `
            -RedirectStandardError (Join-Path $LogDir "$instanceId.err.log") `
            -PassThru -WindowStyle Hidden
        $process.Id | Set-Content $pidFile

        $env:SERVICE_ADDRESS = $oldAddress
        $env:SERVICE_HOST = $oldHost
        $env:SERVICE_INSTANCE_ID = $oldInstance
        $env:SERVICE_PORT = $oldPort
        $env:PLAY_HTTP_PORT = $oldPlayPort
        $env:CONSUL_ADDRESS = $oldConsulAddress
        Wait-Http -Port $port -Name $instanceId -TimeoutSeconds 180
    }
}

function Wait-Http {
    param([int]$Port, [string]$Name, [int]$TimeoutSeconds = 150)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        try {
            $response = Invoke-WebRequest -Uri "http://$ServiceAddress`:$Port/health" -UseBasicParsing -TimeoutSec 3
            if ($response.StatusCode -eq 200) {
                Write-Host "READY $Name http://$ServiceAddress`:$Port/health"
                return
            }
        } catch {}
        Start-Sleep -Seconds 2
    } while ((Get-Date) -lt $deadline)
    throw "Timed out waiting for $Name on port $Port"
}

if ($Stop) {
    if ($StopPort -gt 0) {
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
        Get-ChildItem $PidDir -Filter "*.pid" -ErrorAction SilentlyContinue | ForEach-Object {
            Stop-PidFile $_.FullName
        }
        Write-Host "Stopped local SOA processes."
    }
    exit 0
}

if (-not $SkipConsul) {
    Start-Consul
    Start-Sleep -Seconds 3
}

Start-PlayService -Name "auth-service" -Ports $AuthPorts
Start-PlayService -Name "catalog-service" -Ports $CatalogPorts
Start-PlayService -Name "inventory-service" -Ports $InventoryPorts
Start-PlayService -Name "purchase-service" -Ports $PurchasePorts
Start-PlayService -Name "sales-service" -Ports $SalesPorts
Start-PlayService -Name "api-gateway" -Ports $GatewayPorts

foreach ($port in $GatewayPorts) { Wait-Http -Port $port -Name "api-gateway" }

if ($StartStub) {
    $stubPort = 9100
    $env:SERVICE_ADDRESS = $ServiceAddress
    $process = Start-Process -FilePath "powershell.exe" `
        -ArgumentList "-NoProfile -ExecutionPolicy Bypass -File `"$RepoRoot\tests\gateway-stub\StubService.ps1`" -Port $stubPort -ConsulAddress $ConsulAddress -ServiceAddress $ServiceAddress" `
        -WorkingDirectory $RepoRoot `
        -RedirectStandardOutput (Join-Path $LogDir "gateway-stub.out.log") `
        -RedirectStandardError (Join-Path $LogDir "gateway-stub.err.log") `
        -PassThru -WindowStyle Hidden
    $process.Id | Set-Content (Join-Path $PidDir "gateway-stub.pid")
}

Write-Host "Local SOA started. PIDs: $PidDir"
