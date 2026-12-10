@echo off
setlocal
title KisanSetu Backend (Dev Mode)
color 0A
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0ensure-port.ps1" -Port 8080 -AllowHealthyRunning
set "PORT_EXIT=%errorlevel%"
if %PORT_EXIT% EQU 99 (
    echo [INFO] KisanSetu backend is already running and healthy on port 8080.
    exit /b 0
)
if %PORT_EXIT% NEQ 0 (
    pause
    exit /b 1
)
echo Starting KisanSetu with Dev Profile...
call mvnw.cmd spring-boot:run
set "MVN_EXIT=%errorlevel%"
powershell -NoProfile -Command "try { $h = Invoke-RestMethod 'http://localhost:8080/api/v1/health' -TimeoutSec 2; if ($h.status -eq 'UP') { exit 0 } else { exit 1 } } catch { exit 1 }"
if %errorlevel% EQU 0 (
    echo [OK] KisanSetu backend is active on port 8080 ^(health: UP^).
    exit /b 0
)
if %MVN_EXIT% NEQ 0 (
    echo [ERROR] KisanSetu Dev backend failed with exit code %MVN_EXIT%. See logs above.
    pause
    exit /b %MVN_EXIT%
)
pause
