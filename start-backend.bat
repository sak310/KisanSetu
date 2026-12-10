@echo off
setlocal
title KisanSetu Backend Service
color 0A
echo ========================================================
echo       KisanSetu Agricultural Decision Support System
echo               Starting Spring Boot Backend
echo ========================================================
echo.
cd /d "%~dp0backend"

REM Check Java presence
where java >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] Java is not found in your PATH!
    echo Please install Java 8 or set JAVA_HOME.
    pause
    exit /b 1
)

echo Checking port 8080 availability...
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0backend\ensure-port.ps1" -Port 8080 -AllowHealthyRunning
set "PORT_EXIT=%errorlevel%"
if %PORT_EXIT% EQU 99 (
    echo [INFO] Skipping duplicate launch; KisanSetu backend is already active.
    exit /b 0
)
if %PORT_EXIT% NEQ 0 (
    echo [FAILED] Cannot start KisanSetu backend while port 8080 is unavailable.
    pause
    exit /b 1
)

echo Starting KisanSetu with Dev Profile (H2 In-Memory + Auto-Seeding)...
echo Target health endpoint once started: http://localhost:8080/api/v1/health
echo Press Ctrl+C anytime to stop.
echo.

call mvnw.cmd spring-boot:run
set "MVN_EXIT=%errorlevel%"
powershell -NoProfile -Command "try { $h = Invoke-RestMethod 'http://localhost:8080/api/v1/health' -TimeoutSec 2; if ($h.status -eq 'UP') { exit 0 } else { exit 1 } } catch { exit 1 }"
if %errorlevel% EQU 0 (
    echo [OK] KisanSetu backend is active on port 8080 ^(health: UP^).
    exit /b 0
)
if %MVN_EXIT% NEQ 0 (
    echo.
    echo [ERROR] KisanSetu backend failed to start or exited unexpectedly ^(exit code %MVN_EXIT%^).
    echo Check the Spring Boot error stack trace above for details.
    pause
    exit /b %MVN_EXIT%
)
pause
