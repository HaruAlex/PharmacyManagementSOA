[CmdletBinding(SupportsShouldProcess = $true)]
param(
    [switch]$IncludeSecondInstances,
    [ValidateRange(30, 900)]
    [int]$StartupTimeoutSeconds = 300
)

$ErrorActionPreference = 'Stop'

$repositoryRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$envFile = Join-Path $repositoryRoot '.env'
$servicesFile = Join-Path $PSScriptRoot 'services.conf'

if (-not (Test-Path -LiteralPath $envFile -PathType Leaf)) {
    throw "Khong tim thay file .env tai: $envFile"
}
if (-not (Test-Path -LiteralPath $servicesFile -PathType Leaf)) {
    throw "Khong tim thay file cau hinh: $servicesFile"
}

$dotenvValues = @{}
$lineNumber = 0
foreach ($line in Get-Content -LiteralPath $envFile) {
    $lineNumber++
    if ([string]::IsNullOrWhiteSpace($line) -or $line -match '^\s*#') {
        continue
    }

    $match = [regex]::Match($line, '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=(.*)$')
    if (-not $match.Success) {
        throw "Dong $lineNumber trong .env khong dung dinh dang KEY=VALUE."
    }

    $key = $match.Groups[1].Value
    $value = $match.Groups[2].Value.Trim()
    if ($value.Length -ge 2 -and
        (($value[0] -eq '"' -and $value[$value.Length - 1] -eq '"') -or
         ($value[0] -eq "'" -and $value[$value.Length - 1] -eq "'"))) {
        $value = $value.Substring(1, $value.Length - 2)
    }
    $dotenvValues[$key] = $value
}

foreach ($key in 'DATABASE_URL', 'DATABASE_USER', 'DATABASE_PASSWORD', 'JWT_SECRET', 'APPLICATION_SECRET') {
    if (-not $dotenvValues.ContainsKey($key) -or [string]::IsNullOrWhiteSpace($dotenvValues[$key])) {
        throw "Thieu gia tri bat buoc '$key' trong file .env."
    }
}

if (-not $dotenvValues.ContainsKey('GEMINI_API_KEY') -or [string]::IsNullOrWhiteSpace($dotenvValues['GEMINI_API_KEY']) -or $dotenvValues['GEMINI_API_KEY'] -like 'replace-with-*') {
    Write-Warning 'Chua cau hinh GEMINI_API_KEY hop le trong .env. ai-service van khoi dong (/health xanh) nhung se tra 503 cho yeu cau hoi dap/danh chi muc AI.'
}

$sbtCommand = Get-Command 'sbt' -ErrorAction SilentlyContinue
$nodeCommand = Get-Command 'node' -ErrorAction SilentlyContinue
$npmCommand = Get-Command 'npm.cmd' -ErrorAction SilentlyContinue
$consulCommand = Get-Command 'consul' -ErrorAction SilentlyContinue
if (-not $sbtCommand) { throw 'Khong tim thay sbt trong PATH.' }
if (-not $nodeCommand) { throw 'Khong tim thay Node.js trong PATH.' }
if (-not $npmCommand) { throw 'Khong tim thay npm.cmd trong PATH.' }
if (-not $consulCommand) { throw 'Khong tim thay Consul trong PATH.' }
if (-not (Test-Path -LiteralPath (Join-Path $repositoryRoot 'frontend\node_modules\express'))) {
    throw 'Thieu frontend dependencies. Hay chay npm install trong thu muc frontend truoc.'
}

$backendServices = @()
$gatewayService = $null
$frontendService = $null
$consulPortFromFile = $null

foreach ($line in Get-Content -LiteralPath $servicesFile) {
    if ([string]::IsNullOrWhiteSpace($line) -or $line -match '^\s*#') {
        continue
    }

    $fields = @($line.Split('|') | ForEach-Object { $_.Trim() })
    if ($fields[0] -eq 'CONSUL') {
        if ($fields.Count -lt 4) {
            throw 'Dong CONSUL trong scripts/services.conf thieu cot cong.'
        }
        $consulPortFromFile = [int]$fields[3]
        continue
    }

    if ($fields.Count -ne 4 -and $fields.Count -ne 6) {
        throw "Dong cau hinh service khong hop le: $($fields[0])"
    }

    $serviceName = $fields[0]
    if ($serviceName -eq 'GATEWAY') {
        $projectPath = Join-Path $repositoryRoot 'api-gateway'
    } elseif ($serviceName -eq 'FRONTEND') {
        $projectPath = Join-Path $repositoryRoot 'frontend'
    } else {
        $projectPath = Join-Path $repositoryRoot ($serviceName.ToLowerInvariant() + '-service')
    }
    if (-not (Test-Path -LiteralPath $projectPath -PathType Container)) {
        throw "Khong tim thay thu muc service '$serviceName'."
    }

    $instances = @(
        [pscustomobject]@{ Id = $fields[2]; Port = [int]$fields[3] }
    )
    if ($fields.Count -eq 6 -and $IncludeSecondInstances) {
        $instances += [pscustomobject]@{ Id = $fields[4]; Port = [int]$fields[5] }
    }

    foreach ($instance in $instances) {
        $definition = [pscustomobject]@{
            Name = $serviceName
            ConsulName = $fields[1]
            InstanceId = $instance.Id
            Port = $instance.Port
            ProjectPath = $projectPath
        }

        if ($serviceName -eq 'GATEWAY') {
            $gatewayService = $definition
        } elseif ($serviceName -eq 'FRONTEND') {
            $frontendService = $definition
        } else {
            $backendServices += $definition
        }
    }
}

if (-not $consulPortFromFile) { throw 'Khong tim thay cau hinh CONSUL trong scripts/services.conf.' }
if (-not $gatewayService) { throw 'Khong tim thay cau hinh GATEWAY trong scripts/services.conf.' }
if (-not $frontendService) { throw 'Khong tim thay cau hinh FRONTEND trong scripts/services.conf.' }

$secondInstancesMode = if ($IncludeSecondInstances) { 'included' } else { 'omitted' }
Write-Host "Che do instance thu hai: $secondInstancesMode. Dung -IncludeSecondInstances neu may du tai nguyen."

$consulPort = $consulPortFromFile
if ($dotenvValues.ContainsKey('CONSUL_PORT') -and -not [string]::IsNullOrWhiteSpace($dotenvValues['CONSUL_PORT'])) {
    $parsedConsulPort = 0
    if (-not [int]::TryParse($dotenvValues['CONSUL_PORT'], [ref]$parsedConsulPort)) {
        throw 'CONSUL_PORT trong .env phai la so nguyen.'
    }
    $consulPort = $parsedConsulPort
}

$allServices = @($backendServices) + @($gatewayService) + @($frontendService)
$duplicatePorts = @($allServices | Group-Object Port | Where-Object { $_.Count -gt 1 })
if ($duplicatePorts.Count -gt 0) {
    throw "Cau hinh co cong service bi trung: $($duplicatePorts.Name -join ', ')."
}

function Test-ListeningPort {
    param([int]$Port)
    return [bool](Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
}

function Wait-ForListeningPort {
    param([int]$Port, [int]$TimeoutSeconds)

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-ListeningPort -Port $Port) {
            return
        }
        Start-Sleep -Seconds 2
    }

    throw "Dich vu chua lang nghe tren cong $Port sau $TimeoutSeconds giay. Dung lai de tranh tiep tuc mo them JVM; hay xem cua so service dang mo."
}

function Test-ConsulInstancePassing {
    param(
        [int]$ConsulPort,
        [string]$ConsulName,
        [string]$InstanceId
    )

    try {
        $uri = "http://127.0.0.1:$ConsulPort/v1/health/service/$([uri]::EscapeDataString($ConsulName))?passing=true"
        $entries = @(Invoke-RestMethod -Uri $uri -TimeoutSec 3)
        foreach ($entry in $entries) {
            if ($entry.Service -and $entry.Service.ID -eq $InstanceId) {
                return $true
            }
        }
        return $false
    } catch {
        return $false
    }
}

function Wait-ForServiceReady {
    param(
        [string]$Name,
        [string]$ConsulName,
        [string]$InstanceId,
        [int]$Port,
        [int]$ConsulPort,
        [int]$TimeoutSeconds
    )

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    Wait-ForListeningPort -Port $Port -TimeoutSeconds $TimeoutSeconds

    # Play dev mode (sbt run) khoi tao Guice va dang ky Consul luoi (lazy) khi co request dau tien.
    $healthUri = "http://127.0.0.1:$Port/health"
    $warmedUp = $false
    while ((Get-Date) -lt $deadline) {
        try {
            $resp = Invoke-WebRequest -Uri $healthUri -TimeoutSec 30 -UseBasicParsing
            if ([int]$resp.StatusCode -eq 200) {
                $warmedUp = $true
                break
            }
        } catch {
            # Tiếp tục thử lại cho tới hết deadline trong lúc Play dev hoàn tất khởi tạo
        }
        Start-Sleep -Seconds 2
    }

    if (-not $warmedUp) {
        throw "Dich vu $Name ($InstanceId) tren cong $Port chua tra HTTP 200 tai /health sau $TimeoutSeconds giay. Hay kiem tra cua so log cua service."
    }

    if ($ConsulName -and $ConsulName -ne 'frontend-none') {
        $passing = $false
        while ((Get-Date) -lt $deadline) {
            if (Test-ConsulInstancePassing -ConsulPort $ConsulPort -ConsulName $ConsulName -InstanceId $InstanceId) {
                $passing = $true
                break
            }
            Start-Sleep -Seconds 2
        }
        if (-not $passing) {
            throw "Dich vu $Name ($InstanceId) tren cong $Port da tra 200 /health nhung chua passing tren Consul ($ConsulName) sau $TimeoutSeconds giay."
        }
    }
}

function Test-ConsulReady {
    try {
        $leader = Invoke-RestMethod -Uri $consulUri -TimeoutSec 2
        return -not [string]::IsNullOrWhiteSpace([string]$leader)
    } catch {
        return $false
    }
}

$occupiedServicePorts = @($allServices | Where-Object { Test-ListeningPort -Port $_.Port })
if ($occupiedServicePorts.Count -gt 0) {
    $details = $occupiedServicePorts | ForEach-Object { "$($_.Name) ($($_.InstanceId)): $($_.Port)" }
    throw "Cac cong sau da co tien trinh lang nghe; khong khoi dong de tranh trung cong: $($details -join '; ')"
}

$freeMemoryGb = $null
if (-not $WhatIfPreference) {
    $operatingSystem = Get-CimInstance Win32_OperatingSystem -ErrorAction SilentlyContinue
    if ($operatingSystem) {
        $freeMemoryGb = [math]::Round($operatingSystem.FreePhysicalMemory / 1MB, 1)
        if ($freeMemoryGb -lt 2) {
            Write-Warning "May chi con khoang $freeMemoryGb GB RAM trong. Nen dong cac JVM/service loi cu truoc khi tiep tuc."
        }
    }
}

$consulUri = "http://127.0.0.1:$consulPort/v1/status/leader"
$consulAlreadyRunning = $false
if (Test-ListeningPort -Port $consulPort) {
    if (Test-ConsulReady) {
        $consulAlreadyRunning = $true
    } else {
        throw "Cong Consul $consulPort dang duoc su dung nhung Consul chua san sang."
    }
}

function ConvertTo-PowerShellLiteral {
    param([string]$Value)
    return "'" + $Value.Replace("'", "''") + "'"
}

function Start-ConsoleProcess {
    param(
        [string]$Command
    )

    $encodedCommand = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($Command))
    return Start-Process -FilePath (Join-Path $PSHOME 'powershell.exe') `
        -ArgumentList @('-NoExit', '-NoProfile', '-EncodedCommand', $encodedCommand) `
        -WindowStyle Normal -PassThru
}

if ($consulAlreadyRunning) {
    Write-Host "Consul da chay tai http://127.0.0.1:$consulPort; se dung lai instance hien co."
} elseif ($PSCmdlet.ShouldProcess("Consul :$consulPort", 'Mo Consul dev agent trong cua so rieng')) {
    $consulPath = ConvertTo-PowerShellLiteral $consulCommand.Source
    $consulClientArgument = ConvertTo-PowerShellLiteral '-client=127.0.0.1'
    $consulPortArgument = ConvertTo-PowerShellLiteral "-http-port=$consulPort"
    $consulCommandLine = "& $consulPath 'agent' '-dev' $consulClientArgument $consulPortArgument"
    $consulProcess = Start-ConsoleProcess -Command $consulCommandLine
    Write-Host "Da mo Consul (PID $($consulProcess.Id)); dang cho Consul san sang..."

    $consulReady = $false
    for ($attempt = 0; $attempt -lt 30; $attempt++) {
        Start-Sleep -Seconds 1
        if (Test-ConsulReady) {
            $consulReady = $true
            break
        }
        if ($attempt -eq 29) {
            throw "Consul chua san sang sau 30 giay. Kiem tra cua so Consul (PID $($consulProcess.Id))."
        }
    }
    if ($consulReady) {
        Write-Host "Consul san sang tai http://127.0.0.1:$consulPort."
    }
} else {
    Write-Host "WhatIf: se mo Consul tren cong $consulPort."
}

if (-not $WhatIfPreference) {
    foreach ($key in $dotenvValues.Keys) {
        [Environment]::SetEnvironmentVariable($key, $dotenvValues[$key], 'Process')
    }
}

$powershellServices = @($backendServices) + @($gatewayService)
foreach ($service in $powershellServices) {
    $project = ConvertTo-PowerShellLiteral $service.ProjectPath
    $title = ConvertTo-PowerShellLiteral "$($service.Name) - $($service.InstanceId)"
    $instanceId = ConvertTo-PowerShellLiteral $service.InstanceId
    $port = [string]$service.Port
    $commandLines = @(
        "`$Host.UI.RawUI.WindowTitle = $title"
        "Set-Location -LiteralPath $project"
        "`$env:SERVICE_INSTANCE_ID = $instanceId"
        "`$env:PLAY_HTTP_PORT = '$port'"
        'sbt run'
    )
    $command = $commandLines -join [Environment]::NewLine

    if ($PSCmdlet.ShouldProcess("$($service.Name) $($service.InstanceId) :$port", 'Mo sbt run trong cua so rieng')) {
        $process = Start-ConsoleProcess -Command $command
        Write-Host "Da mo $($service.Name) $($service.InstanceId) tai cong $port (PID $($process.Id)); dang cho warmup /health va Consul passing..."
        Wait-ForServiceReady -Name $service.Name -ConsulName $service.ConsulName -InstanceId $service.InstanceId -Port $service.Port -ConsulPort $consulPort -TimeoutSeconds $StartupTimeoutSeconds
        Write-Host "$($service.Name) $($service.InstanceId) da san sang (HTTP 200 /health, Consul passing)."
    }
}

$frontendPath = ConvertTo-PowerShellLiteral $frontendService.ProjectPath
$frontendTitle = ConvertTo-PowerShellLiteral 'Frontend'
$frontendPort = [string]$frontendService.Port
$frontendCommand = @(
    "`$Host.UI.RawUI.WindowTitle = $frontendTitle"
    "Set-Location -LiteralPath $frontendPath"
    "`$env:PORT = '$frontendPort'"
    'npm.cmd start'
) -join [Environment]::NewLine

if ($PSCmdlet.ShouldProcess("Frontend :$frontendPort", 'Mo frontend trong cua so rieng')) {
    $frontendProcess = Start-ConsoleProcess -Command $frontendCommand
    Write-Host "Da mo frontend tai cong $frontendPort (PID $($frontendProcess.Id))."
}

Write-Host ''
if ($WhatIfPreference) {
    Write-Host 'Da kiem tra cau hinh xem truoc; khong co tien trinh nao duoc khoi dong.'
} else {
    Write-Host 'Da gui lenh khoi dong. Cac cua so rieng se hien thi log; SQL Server phai duoc chay truoc.'
}
Write-Host "Frontend: http://localhost:$frontendPort"
Write-Host "Gateway:  http://localhost:$($gatewayService.Port)"
Write-Host "Consul:   http://localhost:$consulPort/ui/"
