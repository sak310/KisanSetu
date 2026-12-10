param(
    [int]$Port = 8080,
    [switch]$AllowHealthyRunning
)

# Collect ancestor PIDs of this ensure-port.ps1 process so we never terminate our own launcher chain
$ancestors = New-Object System.Collections.Generic.HashSet[int]
$curPid = $PID
while ($curPid -gt 0) {
    [void]$ancestors.Add($curPid)
    $pObj = Get-CimInstance Win32_Process -Filter "ProcessId = $curPid" -ErrorAction SilentlyContinue
    if (-not $pObj -or $ancestors.Contains([int]$pObj.ParentProcessId)) { break }
    $curPid = [int]$pObj.ParentProcessId
}

# 0. Check if an already-healthy KisanSetu instance is running when AllowHealthyRunning is requested
$connsPre = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
if ($connsPre -and $AllowHealthyRunning) {
    try {
        $h = Invoke-RestMethod -Uri "http://localhost:$Port/api/v1/health" -TimeoutSec 2 -ErrorAction Stop
        if ($h -and $h.status -eq "UP") {
            Write-Host "[OK] Existing healthy KisanSetu backend is already running on port $Port (health: UP)." -ForegroundColor Green
            exit 99
        }
    } catch {
        # Port occupied but KisanSetu health did not respond; proceed to inspect/cleanup stale process below
    }
}

# 1. Stop any lingering duplicate KisanSetu backend / MavenWrapperMain instances outside our launcher chain
$javaProcs = Get-CimInstance Win32_Process -Filter "Name LIKE 'java%'" -ErrorAction SilentlyContinue
foreach ($jp in $javaProcs) {
    $jid = [int]$jp.ProcessId
    if ($ancestors.Contains($jid)) { continue }
    $jcmd = [string]$jp.CommandLine
    if ($jcmd -match 'com\.kisansetu\.KisanSetuApplication|kisansetu-backend|kisan-setu-backend' -or
        ($jcmd -match 'MavenWrapperMain' -and $jcmd -match 'KisanSetu')) {
        Write-Host "[INFO] Stopping previous KisanSetu JVM/Maven process (PID $jid)..." -ForegroundColor Yellow
        Stop-Process -Id $jid -Force -ErrorAction SilentlyContinue
    }
}

# 2. Check port availability explicitly
$conns = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
if ($conns) {
    $pids = $conns | Select-Object -ExpandProperty OwningProcess -Unique
    foreach ($procId in $pids) {
        if ($procId -le 0 -or $ancestors.Contains([int]$procId)) { continue }
        $proc = Get-CimInstance Win32_Process -Filter "ProcessId = $procId" -ErrorAction SilentlyContinue
        if (-not $proc) { continue }

        $cmd = [string]$proc.CommandLine
        $isKisanSetu = ($proc.Name -like 'java*') -and ($cmd -match 'com\.kisansetu\.KisanSetuApplication|kisansetu-backend|kisan-setu-backend')

        if ($isKisanSetu) {
            Write-Host "[INFO] Existing KisanSetu backend detected on port $Port (PID $procId). Stopping safely..." -ForegroundColor Yellow
            Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue
        } else {
            Write-Host "[ERROR] Port $Port is currently occupied by another application: $($proc.Name) (PID $procId)." -ForegroundColor Red
            Write-Host "[ERROR] Stop that application or set SERVER_PORT=8081 before starting KisanSetu." -ForegroundColor Red
            exit 1
        }
    }
}

for ($i = 0; $i -lt 12; $i++) {
    $stillBusy = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    if (-not $stillBusy) {
        Write-Host "[OK] Port $Port is clear and ready for KisanSetu." -ForegroundColor Green
        exit 0
    }
    Start-Sleep -Milliseconds 500
}

Write-Host "[ERROR] Port $Port remained occupied after cleanup." -ForegroundColor Red
exit 1
