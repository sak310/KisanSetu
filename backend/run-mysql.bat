@echo off
setlocal
title KisanSetu Backend (MySQL Mode)
color 0A
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0ensure-port.ps1" -Port 8080
if %errorlevel% neq 0 (
    pause
    exit /b 1
)
echo ========================================================
echo Starting KisanSetu with MySQL Profile...
echo Make sure MySQL server is running on port 3306!
echo ========================================================
call mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=mysql"
set "MVN_EXIT=%errorlevel%"
if %MVN_EXIT% neq 0 (
    echo [ERROR] KisanSetu MySQL backend failed with exit code %MVN_EXIT%. Verify MySQL credentials/service and Flyway logs above.
    pause
    exit /b %MVN_EXIT%
)
pause
